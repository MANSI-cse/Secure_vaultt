import struct
import tempfile
import unittest
from pathlib import Path

from ai_engine.audio_stego import decode_data_lsb, embed_data_lsb


def wav_chunk(name, payload):
    padding = b"\0" if len(payload) % 2 else b""
    return name + struct.pack("<I", len(payload)) + payload + padding


def pcm_wav(sample_count=4096):
    fmt = struct.pack("<HHIIHH", 1, 1, 8000, 8000, 1, 8)
    chunks = (
        wav_chunk(b"fmt ", fmt)
        + wav_chunk(b"JUNK", b"odd")
        + wav_chunk(b"data", bytes(sample_count))
        + wav_chunk(b"LIST", b"metadata")
    )
    return b"RIFF" + struct.pack("<I", len(chunks) + 4) + b"WAVE" + chunks


class AudioStegoTests(unittest.TestCase):
    def test_round_trip_with_nonstandard_wav_chunks(self):
        message = "chunk-aware WAV — café"
        original = pcm_wav()

        with tempfile.TemporaryDirectory() as directory:
            source = Path(directory, "source.wav")
            source.write_bytes(original)
            output_path, metrics = embed_data_lsb(source, message, directory)
            encoded = Path(output_path).read_bytes()

            self.assertEqual(decode_data_lsb(output_path), message)
            self.assertEqual(encoded[:12], original[:12])
            self.assertIn(wav_chunk(b"JUNK", b"odd"), encoded)
            self.assertIn(wav_chunk(b"LIST", b"metadata"), encoded)
            self.assertGreater(metrics["mse"], 0)
            self.assertGreater(metrics["bits_embedded"], 0)

    def test_rejects_non_wav_and_over_capacity_messages(self):
        with tempfile.TemporaryDirectory() as directory:
            source = Path(directory, "invalid.wav")
            source.write_bytes(b"not a WAV")
            with self.assertRaisesRegex(ValueError, "RIFF/WAVE"):
                embed_data_lsb(source, "message", directory)

            source.write_bytes(pcm_wav(sample_count=128))
            with self.assertRaisesRegex(ValueError, "too long"):
                embed_data_lsb(source, "x" * 100, directory)


if __name__ == "__main__":
    unittest.main()
