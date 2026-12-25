import hashlib
import os

from cryptography.exceptions import InvalidTag
from cryptography.hazmat.primitives.ciphers.aead import AESGCM


_DNA_MAP = {"00": "A", "01": "C", "10": "G", "11": "T"}
_BINARY_MAP = {base: bits for bits, base in _DNA_MAP.items()}


def text_to_binary(text):
    return "".join(f"{byte:08b}" for byte in text.encode("utf-8"))


def binary_to_dna(binary_string):
    if len(binary_string) % 2 or any(bit not in "01" for bit in binary_string):
        raise ValueError("Binary data must contain an even number of 0 and 1 bits")
    return "".join(_DNA_MAP[binary_string[index:index + 2]]
                   for index in range(0, len(binary_string), 2))


def dna_to_binary(dna_string):
    try:
        return "".join(_BINARY_MAP[base] for base in dna_string)
    except KeyError as error:
        raise ValueError(f"Invalid DNA base: {error.args[0]}") from error


def encode_dna(message):
    """Encode UTF-8 text as DNA bases; this is encoding, not encryption."""
    return binary_to_dna(text_to_binary(message))


def decode_dna(dna_string):
    binary_data = dna_to_binary(dna_string)
    if len(binary_data) % 8:
        raise ValueError("DNA sequence does not contain a complete UTF-8 byte sequence")
    data = bytes(
        int(binary_data[index:index + 8], 2)
        for index in range(0, len(binary_data), 8)
    )
    try:
        return data.decode("utf-8")
    except UnicodeDecodeError as error:
        raise ValueError("DNA sequence does not encode valid UTF-8 text") from error


def _key(password, salt):
    if not password or len(password) < 8:
        raise ValueError("Password must be at least 8 characters")
    return hashlib.scrypt(
        password.encode("utf-8"),
        salt=salt,
        n=2**14,
        r=8,
        p=1,
        dklen=32,
    )


def encrypt_to_dna(message, password):
    """AES-256-GCM encrypt first, then encode salt + nonce + ciphertext as DNA bases."""
    if not isinstance(message, str):
        raise ValueError("Message must be text")
    salt, nonce = os.urandom(16), os.urandom(12)
    data = salt + nonce + AESGCM(_key(password, salt)).encrypt(
        nonce,
        message.encode("utf-8"),
        None,
    )
    return binary_to_dna("".join(f"{byte:08b}" for byte in data))


def decrypt_from_dna(sequence, password):
    if not isinstance(sequence, str):
        raise ValueError("DNA sequence must be text")
    bits = dna_to_binary(sequence.strip().upper())
    if len(bits) % 8 or len(bits) < 44 * 8:
        raise ValueError("DNA sequence is incomplete")
    data = bytes(int(bits[index:index + 8], 2) for index in range(0, len(bits), 8))
    try:
        plain = AESGCM(_key(password, data[:16])).decrypt(
            data[16:28],
            data[28:],
            None,
        )
    except InvalidTag as error:
        raise ValueError("Wrong password or altered sequence") from error
    try:
        return plain.decode("utf-8")
    except UnicodeDecodeError as error:
        raise ValueError("DNA sequence does not encode valid UTF-8 text") from error
