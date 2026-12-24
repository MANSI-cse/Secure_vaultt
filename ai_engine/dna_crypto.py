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
