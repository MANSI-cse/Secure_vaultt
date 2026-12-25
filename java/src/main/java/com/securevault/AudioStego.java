package com.securevault;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** LSB steganography for 16-bit PCM WAV; compatible with the Python service. */
public final class AudioStego {
    private static final byte[] MAGIC = "SVLSB1".getBytes(StandardCharsets.US_ASCII);

    public record Metrics(double mse, double psnr) {}

    private AudioStego() {}

    public static Metrics embed(Path input, Path output, String message) throws IOException {
        byte[] original = Files.readAllBytes(input);
        int[] data = dataChunk(original);
        byte[] text = message.getBytes(StandardCharsets.UTF_8);
        byte[] payload = ByteBuffer.allocate(MAGIC.length + 4 + text.length)
                .put(MAGIC).putInt(text.length).put(text).array();
        int samples = data[1] / 2;
        if (payload.length * 8L > samples) {
            throw new IllegalArgumentException("Message is too long");
        }

        byte[] modified = original.clone();
        for (int index = 0; index < payload.length * 8; index++) {
            int bit = (payload[index / 8] >> (7 - index % 8)) & 1;
            int position = data[0] + index * 2;
            modified[position] = (byte) ((modified[position] & 0xFE) | bit);
        }
        Files.write(output, modified);

        ByteBuffer before = ByteBuffer.wrap(original).order(ByteOrder.LITTLE_ENDIAN);
        ByteBuffer after = ByteBuffer.wrap(modified).order(ByteOrder.LITTLE_ENDIAN);
        double sum = 0;
        for (int position = data[0]; position < data[0] + samples * 2; position += 2) {
            double difference = before.getShort(position) - after.getShort(position);
            sum += difference * difference;
        }
        double mse = sum / samples;
        return new Metrics(
                mse,
                mse == 0 ? Double.POSITIVE_INFINITY : 10 * Math.log10(32767.0 * 32767.0 / mse)
        );
    }

    public static String extract(Path input) throws IOException {
        byte[] audio = Files.readAllBytes(input);
        int[] data = dataChunk(audio);
        ByteBuffer header = ByteBuffer.wrap(read(audio, data, 0, MAGIC.length + 4));
        byte[] magic = new byte[MAGIC.length];
        header.get(magic);
        if (!java.util.Arrays.equals(magic, MAGIC)) {
            throw new IllegalArgumentException("No message found");
        }
        return new String(
                read(audio, data, MAGIC.length + 4, header.getInt()),
                StandardCharsets.UTF_8
        );
    }

    private static byte[] read(byte[] audio, int[] data, int from, int length) {
        if (length < 0 || (from + (long) length) * 8 > data[1] / 2) {
            throw new IllegalArgumentException("No complete message found");
        }
        byte[] output = new byte[length];
        for (int index = 0; index < length * 8; index++) {
            output[index / 8] = (byte) (
                    (output[index / 8] << 1)
                            | (audio[data[0] + (from * 8 + index) * 2] & 1)
            );
        }
        return output;
    }

    private static int[] dataChunk(byte[] wav) {
        ByteBuffer buffer = ByteBuffer.wrap(wav).order(ByteOrder.LITTLE_ENDIAN);
        if (wav.length < 12
                || buffer.getInt(0) != 0x46464952
                || buffer.getInt(8) != 0x45564157) {
            throw new IllegalArgumentException("Input must be a WAV file");
        }
        boolean pcm16 = false;
        for (long at = 12; at + 8 <= wav.length; ) {
            int id = buffer.getInt((int) at);
            int size = buffer.getInt((int) at + 4);
            if (size < 0 || at + 8 + size > wav.length) {
                break;
            }
            if (id == 0x20746d66 && size >= 16) {
                pcm16 = buffer.getShort((int) at + 8) == 1
                        && buffer.getShort((int) at + 22) == 16;
            } else if (id == 0x61746164 && pcm16) {
                return new int[] {(int) at + 8, size};
            }
            at += 8L + size + (size & 1);
        }
        throw new IllegalArgumentException("Only 16-bit PCM WAV is supported");
    }
}
