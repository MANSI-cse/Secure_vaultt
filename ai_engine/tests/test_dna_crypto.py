import unittest

from ai_engine.dna_crypto import decode_dna, encode_dna


class DnaEncodingTests(unittest.TestCase):
    def test_utf8_text_round_trip_uses_only_dna_bases(self):
        text = "SecureVault — café"
        sequence = encode_dna(text)

        self.assertTrue(sequence)
        self.assertLessEqual(set(sequence), set("ACGT"))
        self.assertEqual(decode_dna(sequence), text)


if __name__ == "__main__":
    unittest.main()
