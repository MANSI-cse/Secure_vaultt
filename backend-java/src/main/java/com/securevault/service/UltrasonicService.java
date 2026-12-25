package com.securevault.service;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.zip.CRC32;
import org.springframework.stereotype.Service;

@Service
public class UltrasonicService {
    private static final int RATE = 48_000;
    private static final int SYMBOL = 480;
    private static final double F0 = 18_500;
    private static final double F1 = 19_500;
    private static final int AMPLITUDE = 1000;
    private static final byte[] MAGIC = {'S', 'V', 'U', 'S'};

    public byte[] encode(byte[] wavBytes, String message) {
        if (message == null) {
            message = "";
        }
        byte[] text = message.getBytes(StandardCharsets.UTF_8);
        if (text.length > 255) {
            throw new IllegalArgumentException("Ultrasonic messages are limited to 255 bytes");
        }
        short[] audio = read(wavBytes);
        byte[] packet = packet(text);
        long requiredSamples = (long) packet.length * 8 * SYMBOL;
        if (requiredSamples > audio.length) {
            throw new IllegalArgumentException(String.format(
                    java.util.Locale.ROOT, "Audio must be at least %.1f seconds long",
                    requiredSamples / (double) RATE));
        }
        for (int bitIndex = 0; bitIndex < packet.length * 8; bitIndex++) {
            int bit = (packet[bitIndex / 8] >> (7 - bitIndex % 8)) & 1;
            double frequency = bit == 1 ? F1 : F0;
            for (int sampleIndex = 0; sampleIndex < SYMBOL; sampleIndex++) {
                double window = 0.5 - 0.5 * Math.cos(2 * Math.PI * sampleIndex / (SYMBOL - 1));
                double tone = AMPLITUDE * window * Math.sin(
                        2 * Math.PI * frequency * sampleIndex / RATE);
                int position = bitIndex * SYMBOL + sampleIndex;
                audio[position] = (short) Math.max(Short.MIN_VALUE,
                        Math.min(Short.MAX_VALUE, (int) (audio[position] + tone)));
            }
        }
        return createWav(audio);
    }

    public String decode(byte[] wavBytes) {
        short[] audio = read(wavBytes);
        int availableBits = audio.length / SYMBOL;
        byte[] header = readBytes(audio, 0, 5, availableBits);
        if (header.length != 5 || !java.util.Arrays.equals(MAGIC,
                java.util.Arrays.copyOf(header, MAGIC.length))) {
            throw new IllegalArgumentException("No ultrasonic message found");
        }
        int bodyLength = Byte.toUnsignedInt(header[4]) + 4;
        byte[] body = readBytes(audio, 5, bodyLength, availableBits);
        if (body.length != bodyLength) {
            throw new IllegalArgumentException("No ultrasonic message found");
        }
        byte[] text = java.util.Arrays.copyOf(body, body.length - 4);
        CRC32 crc = new CRC32();
        crc.update(text);
        long expected = Integer.toUnsignedLong(ByteBuffer.wrap(body, body.length - 4, 4)
                .order(ByteOrder.BIG_ENDIAN).getInt());
        if (crc.getValue() != expected) {
            throw new IllegalArgumentException("Message is damaged (checksum mismatch)");
        }
        try {
            return StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(text)).toString();
        } catch (CharacterCodingException exception) {
            throw new IllegalArgumentException("Ultrasonic payload does not contain valid UTF-8 text", exception);
        }
    }

    private static byte[] packet(byte[] text) {
        CRC32 crc = new CRC32();
        crc.update(text);
        ByteBuffer packet = ByteBuffer.allocate(MAGIC.length + 1 + text.length + 4)
                .order(ByteOrder.BIG_ENDIAN);
        packet.put(MAGIC).put((byte) text.length).put(text).putInt((int) crc.getValue());
        return packet.array();
    }

    private static byte[] readBytes(short[] audio, int startByte, int length, int availableBits) {
        if ((long) startByte + length > availableBits / 8) {
            return new byte[0];
        }
        byte[] output = new byte[length];
        for (int index = 0; index < length * 8; index++) {
            int bitIndex = startByte * 8 + index;
            double tone0 = 0;
            double tone1 = 0;
            for (int sampleIndex = 0; sampleIndex < SYMBOL; sampleIndex++) {
                double sample = audio[bitIndex * SYMBOL + sampleIndex];
                double window = 0.5 - 0.5 * Math.cos(2 * Math.PI * sampleIndex / (SYMBOL - 1));
                double angle0 = 2 * Math.PI * F0 * sampleIndex / RATE;
                double angle1 = 2 * Math.PI * F1 * sampleIndex / RATE;
                tone0 += sample * window * Math.sin(angle0);
                tone1 += sample * window * Math.sin(angle1);
            }
            int bit = Math.abs(tone1) > Math.abs(tone0) ? 1 : 0;
            output[index / 8] = (byte) ((output[index / 8] << 1) | bit);
        }
        return output;
    }

    private static short[] read(byte[] bytes) {
        if (bytes.length < 44
                || !ascii(bytes, 0, "RIFF")
                || !ascii(bytes, 8, "WAVE")
                || !ascii(bytes, 12, "fmt ")
                || !ascii(bytes, 36, "data")) {
            throw new IllegalArgumentException("Input must be a PCM WAV file");
        }
        ByteBuffer header = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
        if (Short.toUnsignedInt(header.getShort(20)) != 1
                || Short.toUnsignedInt(header.getShort(22)) != 1
                || header.getInt(24) != RATE
                || Short.toUnsignedInt(header.getShort(34)) != 16) {
            throw new IllegalArgumentException("Ultrasonic mode needs a 48 kHz, 16-bit, mono WAV");
        }
        int dataSize = header.getInt(40);
        if (dataSize < 0 || dataSize > bytes.length - 44) {
            throw new IllegalArgumentException("Input must be a PCM WAV file");
        }
        short[] samples = new short[dataSize / 2];
        ByteBuffer data = ByteBuffer.wrap(bytes, 44, samples.length * 2).order(ByteOrder.LITTLE_ENDIAN);
        for (int index = 0; index < samples.length; index++) {
            samples[index] = data.getShort();
        }
        return samples;
    }

    private static byte[] createWav(short[] samples) {
        ByteBuffer buffer = ByteBuffer.allocate(44 + samples.length * 2).order(ByteOrder.LITTLE_ENDIAN);
        buffer.put("RIFF".getBytes(StandardCharsets.US_ASCII)).putInt(36 + samples.length * 2);
        buffer.put("WAVEfmt ".getBytes(StandardCharsets.US_ASCII));
        buffer.putInt(16).putShort((short) 1).putShort((short) 1);
        buffer.putInt(RATE).putInt(RATE * 2).putShort((short) 2).putShort((short) 16);
        buffer.put("data".getBytes(StandardCharsets.US_ASCII)).putInt(samples.length * 2);
        for (short sample : samples) {
            buffer.putShort(sample);
        }
        return buffer.array();
    }

    private static boolean ascii(byte[] data, int at, String value) {
        for (int index = 0; index < value.length(); index++) {
            if (data[at + index] != (byte) value.charAt(index)) {
                return false;
            }
        }
        return true;
    }
}
