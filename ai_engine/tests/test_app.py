import base64
import hashlib
import hmac
import io
import json
import os
import struct
import tempfile
import time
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
        self.previous_jwt_secret = os.environ.get("JWT_SECRET")
        os.environ["JWT_SECRET"] = "test-jwt-secret"
        self.token = self.make_token()
        self.temp_dir = tempfile.TemporaryDirectory()
        self.original_upload_folder = app.config["UPLOAD_FOLDER"]
        app.config["UPLOAD_FOLDER"] = self.temp_dir.name
        self.client = app.test_client()

    def tearDown(self):
        app.config["UPLOAD_FOLDER"] = self.original_upload_folder
        self.temp_dir.cleanup()
        if self.previous_jwt_secret is None:
            os.environ.pop("JWT_SECRET", None)
        else:
            os.environ["JWT_SECRET"] = self.previous_jwt_secret

    @staticmethod
    def make_token():
        encode = lambda value: base64.urlsafe_b64encode(
            json.dumps(value, separators=(",", ":")).encode()
        ).rstrip(b"=").decode()
        header = encode({"alg": "HS256", "typ": "JWT"})
        payload = encode({"id": "test-user", "exp": time.time() + 300})
        signing_input = f"{header}.{payload}"
        signature = base64.urlsafe_b64encode(
            hmac.new(b"test-jwt-secret", signing_input.encode(), hashlib.sha256).digest()
        ).rstrip(b"=").decode()
        return f"{signing_input}.{signature}"

    def test_audio_encode_download_decode_and_cors(self):
        origin = "http://localhost:3000"
        encoded = self.client.post(
            "/api/stego/audio-encode",
            data={
                "audio": (io.BytesIO(pcm_wav()), "../../input.wav"),
                "message": "API round trip",
            },
            headers={"Origin": origin, "Authorization": f"Bearer {self.token}"},
            content_type="multipart/form-data",
        )
        self.assertEqual(encoded.status_code, 200)
        self.assertEqual(encoded.headers["Access-Control-Allow-Origin"], origin)
        stored_files = list(Path(self.temp_dir.name).iterdir())
        self.assertEqual(len(stored_files), 1)
        self.assertTrue(stored_files[0].name.startswith("stego_"))

        download_url = encoded.get_json()["encoded_audio_url"]
        download = self.client.get(
            download_url, headers={"Authorization": f"Bearer {self.token}"}
        )
        self.assertEqual(download.status_code, 200)
        encoded_wav = download.get_data()
        download.close()
        decoded = self.client.post(
            "/api/stego/audio-decode",
            data={"audio": (io.BytesIO(encoded_wav), "encoded.wav")},
            headers={"Authorization": f"Bearer {self.token}"},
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
            headers={"Authorization": f"Bearer {self.token}"},
            content_type="multipart/form-data",
        )

        self.assertEqual(response.status_code, 413)
        self.assertIn("10 MB limit", response.get_json()["error"])

    def test_stego_api_requires_a_valid_signed_token(self):
        unauthorized = self.client.post("/api/stego/audio-decode")
        self.assertEqual(unauthorized.status_code, 401)

        invalid = self.client.post(
            "/api/stego/audio-decode",
            headers={"Authorization": "Bearer invalid.token.value"},
        )
        self.assertEqual(invalid.status_code, 401)

        preflight = self.client.options(
            "/api/stego/audio-encode",
            headers={
                "Origin": "http://localhost:3000",
                "Access-Control-Request-Method": "POST",
                "Access-Control-Request-Headers": "authorization,content-type",
            },
        )
        self.assertEqual(preflight.status_code, 200)


if __name__ == "__main__":
    unittest.main()
