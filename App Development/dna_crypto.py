def text_to_binary(text):
    return ''.join(format(ord(i), '08b') for i in text)

def binary_to_dna(binary_string):
    # Mapping table: 00 -> A, 01 -> C, 10 -> G, 11 -> T
    dna_map = {'00': 'A', '01': 'C', '10': 'G', '11': 'T'}
    dna_seq = ""
    # Process 2 bits at a time
    for i in range(0, len(binary_string), 2):
        chunk = binary_string[i:i+2]
        # Pad with 0 if odd length
        if len(chunk) == 1:
            chunk += '0'
        dna_seq += dna_map.get(chunk, 'A')
    return dna_seq

def dna_to_binary(dna_string):
    reverse_map = {'A': '00', 'C': '01', 'G': '10', 'T': '11'}
    return "".join(reverse_map.get(base, '00') for base in dna_string)

def encode_dna(message):
    """ Converts a secret message into a DNA sequence """
    binary_data = text_to_binary(message)
    return binary_to_dna(binary_data)
