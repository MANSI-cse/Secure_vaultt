package com.securevault.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class AudioLsbServiceTest {
    private final AudioLsbService audio = new AudioLsbService();

    @Test
    void embedsUtf8AcrossChunkedPcmWavAndReportsMetrics() {
        byte[] source = pcmWav(4096);
        var encoded = audio.encode(source, "chunk-aware WAV — café");
        assertEquals("chunk-aware WAV — café", audio.decode(encoded.wav()));
        assertEquals("RIFF", new String(encoded.wav(), 0, 4, StandardCharsets.US_ASCII));
        assertEquals("JUNK", new String(encoded.wav(), 36, 4, StandardCharsets.US_ASCII));
        org.junit.jupiter.api.Assertions.assertTrue((double) encoded.metrics().get("mse") > 0);
        org.junit.jupiter.api.Assertions.assertTrue((long) encoded.metrics().get("bits_embedded") > 0);
    }

    @Test
    void rejectsInvalidWavsAndOverCapacityPayloads() {
        assertThrows(IllegalArgumentException.class, () -> audio.encode("not a WAV".getBytes(), "x"));
        assertThrows(IllegalArgumentException.class, () -> audio.encode(pcmWav(128), "x".repeat(100)));
    }

    private static byte[] pcmWav(int samples) {
        ByteArrayOutputStream chunks = new ByteArrayOutputStream();
        chunk(chunks, "fmt ", new byte[] {1, 0, 1, 0, 0x40, 0x1f, 0, 0,
                0x40, 0x1f, 0, 0, 1, 0, 8, 0});
        chunk(chunks, "JUNK", new byte[] {1, 2, 3});
        chunk(chunks, "data", new byte[samples]);
        ByteArrayOutputStream wav = new ByteArrayOutputStream();
        wav.writeBytes("RIFF".getBytes(StandardCharsets.US_ASCII));
        wav.writeBytes(le32(chunks.size() + 4));
        wav.writeBytes("WAVE".getBytes(StandardCharsets.US_ASCII));
        wav.writeBytes(chunks.toByteArray());
        return wav.toByteArray();
    }

    private static void chunk(ByteArrayOutputStream out, String name, byte[] payload) {
        out.writeBytes(name.getBytes(StandardCharsets.US_ASCII));
        out.writeBytes(le32(payload.length));
        out.writeBytes(payload);
        if ((payload.length & 1) != 0) {
            out.write(0);
        }
    }

    private static byte[] le32(int value) {
        return ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(value).array();
    }
}
