import tempfile
import unittest
import wave
from pathlib import Path

from ai_engine.dna_crypto import decrypt_from_dna, encrypt_to_dna
from ai_engine.ultrasonic import decode_ultrasonic, embed_ultrasonic


class NewFeatureTests(unittest.TestCase):
    def test_encrypted_dna_round_trip_and_wrong_password(self):
        sequence = encrypt_to_dna("secret café", "correct-password")
        self.assertLessEqual(set(sequence), set("ACGT"))
        self.assertEqual(decrypt_from_dna(sequence, "correct-password"), "secret café")
        with self.assertRaises(ValueError):
            decrypt_from_dna(sequence, "wrong-password")

    def test_ultrasonic_round_trip(self):
        with tempfile.TemporaryDirectory() as folder:
            source = str(Path(folder, "silence.wav"))
            with wave.open(source, "wb") as wav:
                wav.setnchannels(1)
                wav.setsampwidth(2)
                wav.setframerate(48000)
                wav.writeframes(bytes(48000 * 2 * 3))
            output = embed_ultrasonic(source, "hello", folder)
            self.assertEqual(decode_ultrasonic(output), "hello")
