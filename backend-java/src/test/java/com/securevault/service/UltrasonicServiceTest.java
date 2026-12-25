package com.securevault.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class UltrasonicServiceTest {
    private final UltrasonicService ultrasonic = new UltrasonicService();

    @Test
    void fileBasedFskRoundTripsMessageAndRejectsShortCarrier() {
        byte[] carrier = silence(48_000 * 3);
        byte[] encoded = ultrasonic.encode(carrier, "hello");
        assertEquals("hello", ultrasonic.decode(encoded));
        assertThrows(IllegalArgumentException.class, () -> ultrasonic.encode(silence(1000), "hello"));
    }

    private static byte[] silence(int samples) {
        ByteBuffer wav = ByteBuffer.allocate(44 + samples * 2).order(ByteOrder.LITTLE_ENDIAN);
        wav.put("RIFF".getBytes(StandardCharsets.US_ASCII)).putInt(36 + samples * 2);
        wav.put("WAVEfmt ".getBytes(StandardCharsets.US_ASCII)).putInt(16);
        wav.putShort((short) 1).putShort((short) 1);
        wav.putInt(48_000).putInt(96_000).putShort((short) 2).putShort((short) 16);
        wav.put("data".getBytes(StandardCharsets.US_ASCII)).putInt(samples * 2);
        return wav.array();
    }
}
