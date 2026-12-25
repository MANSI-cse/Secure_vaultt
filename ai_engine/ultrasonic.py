"""Binary FSK near 19 kHz, mixed into a 48 kHz, 16-bit mono WAV file.

Tested file-to-file only, not through speakers and a microphone.
"""
import os
import uuid
import wave
import zlib

import numpy as np

RATE = 48000
SYMBOL = 480
F0, F1 = 18500, 19500
MAGIC = b"SVUS"
AMPLITUDE = 1000


def _read(path):
    try:
        with wave.open(str(path), "rb") as wav:
            if (wav.getframerate(), wav.getsampwidth(), wav.getnchannels()) != (RATE, 2, 1):
                raise ValueError("Ultrasonic mode needs a 48 kHz, 16-bit, mono WAV")
            return np.frombuffer(wav.readframes(wav.getnframes()), dtype="<i2").astype(float)
    except (wave.Error, EOFError) as error:
        raise ValueError("Input must be a PCM WAV file") from error


def embed_ultrasonic(path, message, output_dir):
    data = message.encode("utf-8")
    if len(data) > 255:
        raise ValueError("Ultrasonic messages are limited to 255 bytes")
    packet = MAGIC + bytes([len(data)]) + data + zlib.crc32(data).to_bytes(4, "big")
    bits = np.unpackbits(np.frombuffer(packet, dtype=np.uint8))
    audio = _read(path)
    if len(bits) * SYMBOL > len(audio):
        raise ValueError(f"Audio must be at least {len(bits) * SYMBOL / RATE:.1f} seconds long")
    time = np.arange(SYMBOL) / RATE
    window = np.hanning(SYMBOL)
    out = audio.copy()
    for index, bit in enumerate(bits):
        tone = AMPLITUDE * window * np.sin(
            2 * np.pi * (F1 if bit else F0) * time
        )
        out[index * SYMBOL:(index + 1) * SYMBOL] += tone
    output = os.path.join(output_dir, f"ultra_{uuid.uuid4().hex}.wav")
    with wave.open(output, "wb") as wav:
        wav.setnchannels(1)
        wav.setsampwidth(2)
        wav.setframerate(RATE)
        wav.writeframes(np.clip(out, -32768, 32767).astype("<i2").tobytes())
    return output


def decode_ultrasonic(path):
    audio = _read(path)
    time = np.arange(SYMBOL) / RATE
    window = np.hanning(SYMBOL)
    refs = [
        window * np.exp(-2j * np.pi * frequency * time)
        for frequency in (F0, F1)
    ]
    count = len(audio) // SYMBOL

    def read(start, length):
        if (start + length) * 8 > count:
            raise ValueError("No ultrasonic message found")
        bits = []
        for index in range(start * 8, (start + length) * 8):
            block = audio[index * SYMBOL:(index + 1) * SYMBOL]
            bits.append(abs(np.dot(block, refs[1])) > abs(np.dot(block, refs[0])))
        return np.packbits(bits).tobytes()

    header = read(0, 5)
    if header[:4] != MAGIC:
        raise ValueError("No ultrasonic message found")
    body = read(5, header[4] + 4)
    data = body[:-4]
    if zlib.crc32(data).to_bytes(4, "big") != body[-4:]:
        raise ValueError("Message is damaged (checksum mismatch)")
    try:
        return data.decode("utf-8")
    except UnicodeDecodeError as error:
        raise ValueError("Ultrasonic payload does not contain valid UTF-8 text") from error
