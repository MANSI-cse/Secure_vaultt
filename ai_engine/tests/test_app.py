import io
import struct
import tempfile
import unittest
from pathlib import Path

from ai_engine.app import app


def wav_chunk(name, payload):
    padding = b"\0" if len(payload) % 2 else b""
    return name + struct.pack("<I", len(payload)) + payload + padding


def pcm_wav(sample_count=4096):
    fmt = struct.pack("<HHIIHH", 1, 1, 8000, 8000, 1, 8)
    chunks = wav_chunk(b"fmt ", fmt) + wav_chunk(b"JUNK", b"odd")
    chunks += wav_chunk(b"data", bytes(sample_count))
    return b"RIFF" + struct.pack("<I", len(chunks) + 4) + b"WAVE" + chunks


class FlaskApiTests(unittest.TestCase):
    def setUp(self):
        self.temp_dir = tempfile.TemporaryDirectory()
        self.original_upload_folder = app.config["UPLOAD_FOLDER"]
        app.config["UPLOAD_FOLDER"] = self.temp_dir.name
        self.client = app.test_client()

    def tearDown(self):
        app.config["UPLOAD_FOLDER"] = self.original_upload_folder
        self.temp_dir.cleanup()

    def test_audio_encode_download_decode_and_cors(self):
        origin = "http://localhost:3000"
        encoded = self.client.post(
            "/api/stego/audio-encode",
            data={
                "audio": (io.BytesIO(pcm_wav()), "../../input.wav"),
                "message": "API round trip",
            },
            headers={"Origin": origin},
            content_type="multipart/form-data",
        )
        self.assertEqual(encoded.status_code, 200)
        self.assertEqual(encoded.headers["Access-Control-Allow-Origin"], origin)
        stored_files = list(Path(self.temp_dir.name).iterdir())
        self.assertEqual(len(stored_files), 1)
        self.assertTrue(stored_files[0].name.startswith("stego_"))

        download_url = encoded.get_json()["encoded_audio_url"]
        download = self.client.get(download_url)
        self.assertEqual(download.status_code, 200)
        encoded_wav = download.get_data()
        download.close()
        decoded = self.client.post(
            "/api/stego/audio-decode",
            data={"audio": (io.BytesIO(encoded_wav), "encoded.wav")},
            content_type="multipart/form-data",
        )
        self.assertEqual(decoded.get_json()["message"], "API round trip")

        disallowed = self.client.get(
            "/api/ai/health", headers={"Origin": "https://untrusted.example"}
        )
        self.assertNotIn("Access-Control-Allow-Origin", disallowed.headers)

    def test_audio_upload_over_limit_returns_413(self):
        response = self.client.post(
            "/api/stego/audio-decode",
            data={
                "audio": (
                    io.BytesIO(b"x" * (10 * 1024 * 1024 + 1)),
                    "too-large.wav",
                ),
            },
            content_type="multipart/form-data",
        )

        self.assertEqual(response.status_code, 413)
        self.assertIn("10 MB limit", response.get_json()["error"])


if __name__ == "__main__":
    unittest.main()
