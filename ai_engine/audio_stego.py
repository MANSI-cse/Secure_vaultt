"""LSB steganography for uncompressed PCM WAV files."""

import math
import os
import struct
import uuid


_MAGIC = b"SVLSB1"
_HEADER_SIZE = len(_MAGIC) + 4


def _wav_layout(audio):
    if len(audio) < 12 or audio[:4] != b"RIFF" or audio[8:12] != b"WAVE":
        raise ValueError("Input must be a RIFF/WAVE file")

    riff_end = 8 + struct.unpack_from("<I", audio, 4)[0]
    if riff_end > len(audio) or riff_end < 12:
        raise ValueError("WAV RIFF size is invalid or truncated")

    fmt = None
    data_chunks = []
    offset = 12
    while offset < riff_end:
        if riff_end - offset < 8:
            raise ValueError("WAV contains a truncated chunk header")

        chunk_id = audio[offset:offset + 4]
        chunk_size = struct.unpack_from("<I", audio, offset + 4)[0]
        chunk_start = offset + 8
        chunk_end = chunk_start + chunk_size
        if chunk_end > riff_end:
            raise ValueError(f"WAV {chunk_id.decode('ascii', 'replace')} chunk is truncated")

        if chunk_id == b"fmt ":
            if chunk_size < 16:
                raise ValueError("WAV format chunk is too short")
            fmt = struct.unpack_from("<HHIIHH", audio, chunk_start)
        elif chunk_id == b"data":
            data_chunks.append((chunk_start, chunk_size))

        offset = chunk_end + (chunk_size & 1)
        if offset > riff_end:
            raise ValueError("WAV is missing required chunk padding")

    if fmt is None:
        raise ValueError("WAV format chunk is missing")
    audio_format, channels, _, _, block_align, bits_per_sample = fmt
    if audio_format != 1:
        raise ValueError("Only uncompressed PCM WAV files are supported")
    if channels < 1 or bits_per_sample not in (8, 16, 24, 32):
        raise ValueError("WAV must contain 8-, 16-, 24- or 32-bit PCM samples")

    sample_width = bits_per_sample // 8
    if block_align != channels * sample_width:
        raise ValueError("WAV PCM block alignment is invalid")
    if not data_chunks:
        raise ValueError("WAV data chunk is missing")
    if any(size % block_align for _, size in data_chunks):
        raise ValueError("WAV data chunk ends in an incomplete PCM frame")

    return data_chunks, sample_width, block_align


def _carrier_offsets(data_chunks, sample_width, block_align):
    for start, size in data_chunks:
        for frame_start in range(start, start + size, block_align):
            for sample_start in range(frame_start, frame_start + block_align, sample_width):
                yield sample_start


def _bytes_to_bits(value):
    for byte in value:
        for shift in range(7, -1, -1):
            yield (byte >> shift) & 1


def _sample_mse(original, modified, data_chunks, sample_width):
    """MSE over decoded PCM samples, plus the peak amplitude for that bit depth."""
    signed = sample_width > 1
    total = count = 0
    for start, size in data_chunks:
        for index in range(start, start + size, sample_width):
            original_sample = int.from_bytes(
                original[index:index + sample_width],
                "little",
                signed=signed,
            )
            modified_sample = int.from_bytes(
                modified[index:index + sample_width],
                "little",
                signed=signed,
            )
            total += (original_sample - modified_sample) ** 2
            count += 1
    peak = 2 ** (8 * sample_width - 1) - 1 if signed else 255
    return (total / count if count else 0.0), peak


def embed_data_lsb(filepath, message, output_dir=None):
    """Embed UTF-8 text in PCM sample LSBs and return the output path and metrics."""
    if not isinstance(message, str):
        raise ValueError("Message must be text")

    with open(filepath, "rb") as source:
        original = source.read()
    data_chunks, sample_width, block_align = _wav_layout(original)
    message_bytes = message.encode("utf-8")
    if len(message_bytes) > 0xFFFFFFFF:
        raise ValueError("Message is too long")
    payload = _MAGIC + struct.pack(">I", len(message_bytes)) + message_bytes
    bit_count = len(payload) * 8
    capacity = sum(size // sample_width for _, size in data_chunks)
    if bit_count > capacity:
        raise ValueError("Message is too long for this WAV file")

    modified = bytearray(original)
    for offset, bit in zip(
        _carrier_offsets(data_chunks, sample_width, block_align),
        _bytes_to_bits(payload),
    ):
        modified[offset] = (modified[offset] & 0xFE) | bit

    mse, peak = _sample_mse(original, modified, data_chunks, sample_width)
    metrics = {
        "psnr": round(10 * math.log10(peak ** 2 / mse), 2) if mse else None,
        "mse": round(mse, 6),
        "bits_embedded": bit_count,
        "capacity_used_percent": round(bit_count / capacity * 100, 2) if capacity else 0,
    }

    output_dir = output_dir or os.path.join(os.path.dirname(__file__), "uploads")
    os.makedirs(output_dir, exist_ok=True)
    output_path = os.path.join(output_dir, f"stego_{uuid.uuid4().hex}.wav")
    with open(output_path, "wb") as output:
        output.write(modified)
    return output_path, metrics


def decode_data_lsb(filepath):
    """Extract and decode a SecureVault UTF-8 payload from PCM sample LSBs."""
    with open(filepath, "rb") as source:
        audio = source.read()
    data_chunks, sample_width, block_align = _wav_layout(audio)
    offsets = _carrier_offsets(data_chunks, sample_width, block_align)

    def read_bytes(count):
        result = bytearray()
        current = 0
        bits_read = 0
        for offset in offsets:
            current = (current << 1) | (audio[offset] & 1)
            bits_read += 1
            if bits_read == 8:
                result.append(current)
                if len(result) == count:
                    return bytes(result)
                current = 0
                bits_read = 0
        return bytes(result)

    header = read_bytes(_HEADER_SIZE)
    if len(header) != _HEADER_SIZE or header[:len(_MAGIC)] != _MAGIC:
        raise ValueError("No SecureVault LSB message was found in this WAV file")

    message_length = struct.unpack(">I", header[len(_MAGIC):])[0]
    message_bytes = read_bytes(message_length)
    if len(message_bytes) != message_length:
        raise ValueError("Embedded WAV message is truncated")
    try:
        return message_bytes.decode("utf-8")
    except UnicodeDecodeError as error:
        raise ValueError("Embedded message is not valid UTF-8") from error
