package com.securevault.service;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

@Service
public class AudioLsbService {
    private static final byte[] MAGIC = "SVLSB1".getBytes(StandardCharsets.US_ASCII);

    public record Encoded(byte[] wav, Map<String, Object> metrics) {}

    public Encoded encode(byte[] original, String message) {
        if (message == null) {
            throw new IllegalArgumentException("Message must be text");
        }
        WavLayout layout = parse(original);
        byte[] text = message.getBytes(StandardCharsets.UTF_8);
        ByteBuffer payload = ByteBuffer.allocate(MAGIC.length + 4 + text.length).order(ByteOrder.BIG_ENDIAN);
        payload.put(MAGIC).putInt(text.length).put(text);
        long bitCount = (long) payload.capacity() * 8;
        long capacity = layout.samples();
        if (bitCount > capacity) {
            throw new IllegalArgumentException("Message is too long for this WAV file");
        }

        byte[] modified = original.clone();
        int bitIndex = 0;
        for (DataChunk chunk : layout.chunks()) {
            int end = chunk.offset() + chunk.size();
            for (int frame = chunk.offset(); frame < end; frame += layout.blockAlign()) {
                for (int sample = frame; sample < frame + layout.blockAlign(); sample += layout.sampleWidth()) {
                    if (bitIndex >= bitCount) {
                        break;
                    }
                    int bit = (payload.get(bitIndex / 8) >> (7 - bitIndex % 8)) & 1;
                    modified[sample] = (byte) ((modified[sample] & 0xfe) | bit);
                    bitIndex++;
                }
            }
        }

        double sumSquares = 0;
        long sampleCount = 0;
        for (DataChunk chunk : layout.chunks()) {
            int end = chunk.offset() + chunk.size();
            for (int sample = chunk.offset(); sample < end; sample += layout.sampleWidth()) {
                long difference = readSample(original, sample, layout.sampleWidth())
                        - readSample(modified, sample, layout.sampleWidth());
                sumSquares += (double) difference * difference;
                sampleCount++;
            }
        }
        double mse = sampleCount == 0 ? 0 : sumSquares / sampleCount;
        long peak = layout.sampleWidth() == 1 ? 255 : (1L << (layout.sampleWidth() * 8 - 1)) - 1;
        Double psnr = mse == 0 ? null : round(10 * Math.log10((double) peak * peak / mse), 2);
        Map<String, Object> metrics = Map.of(
                "psnr", psnr == null ? "" : psnr,
                "mse", round(mse, 6),
                "bits_embedded", bitCount,
                "capacity_used_percent", round(capacity == 0 ? 0 : bitCount * 100.0 / capacity, 2));
        if (psnr == null) {
            metrics = new java.util.LinkedHashMap<>(metrics);
            metrics.put("psnr", null);
        }
        return new Encoded(modified, metrics);
    }

    public String decode(byte[] audio) {
        WavLayout layout = parse(audio);
        Carrier carrier = new Carrier(audio, layout);
        byte[] header = carrier.read(MAGIC.length + 4);
        if (header.length != MAGIC.length + 4
                || !java.util.Arrays.equals(MAGIC, java.util.Arrays.copyOf(header, MAGIC.length))) {
            throw new IllegalArgumentException("No SecureVault LSB message was found in this WAV file");
        }
        long length = Integer.toUnsignedLong(ByteBuffer.wrap(header, MAGIC.length, 4)
                .order(ByteOrder.BIG_ENDIAN).getInt());
        if (length > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Embedded WAV message is truncated");
        }
        byte[] text = carrier.read((int) length);
        if (text.length != length) {
            throw new IllegalArgumentException("Embedded WAV message is truncated");
        }
        try {
            return StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(text)).toString();
        } catch (CharacterCodingException exception) {
            throw new IllegalArgumentException("Embedded message is not valid UTF-8", exception);
        }
    }

    private static WavLayout parse(byte[] audio) {
        if (audio.length < 12 || !ascii(audio, 0, "RIFF") || !ascii(audio, 8, "WAVE")) {
            throw new IllegalArgumentException("Input must be a RIFF/WAVE file");
        }
        long riffEndLong = 8L + uint32(audio, 4);
        if (riffEndLong > audio.length || riffEndLong < 12) {
            throw new IllegalArgumentException("WAV RIFF size is invalid or truncated");
        }
        int riffEnd = (int) riffEndLong;
        int channels = 0;
        int blockAlign = 0;
        int bits = 0;
        boolean hasFormat = false;
        List<DataChunk> chunks = new ArrayList<>();
        int offset = 12;
        while (offset < riffEnd) {
            if (riffEnd - offset < 8) {
                throw new IllegalArgumentException("WAV contains a truncated chunk header");
            }
            long sizeLong = uint32(audio, offset + 4);
            long endLong = offset + 8L + sizeLong;
            if (endLong > riffEnd) {
                throw new IllegalArgumentException("WAV chunk is truncated");
            }
            int size = (int) sizeLong;
            int content = offset + 8;
            if (ascii(audio, offset, "fmt ")) {
                if (size < 16) {
                    throw new IllegalArgumentException("WAV format chunk is too short");
                }
                int format = uint16(audio, content);
                channels = uint16(audio, content + 2);
                blockAlign = uint16(audio, content + 12);
                bits = uint16(audio, content + 14);
                if (format != 1) {
                    throw new IllegalArgumentException("Only uncompressed PCM WAV files are supported");
                }
                hasFormat = true;
            } else if (ascii(audio, offset, "data")) {
                chunks.add(new DataChunk(content, size));
            }
            long next = endLong + (size & 1);
            if (next > riffEnd) {
                throw new IllegalArgumentException("WAV is missing required chunk padding");
            }
            offset = (int) next;
        }
        if (!hasFormat) {
            throw new IllegalArgumentException("WAV format chunk is missing");
        }
        if (channels < 1 || !List.of(8, 16, 24, 32).contains(bits)) {
            throw new IllegalArgumentException("WAV must contain 8-, 16-, 24- or 32-bit PCM samples");
        }
        int sampleWidth = bits / 8;
        if (blockAlign != channels * sampleWidth) {
            throw new IllegalArgumentException("WAV PCM block alignment is invalid");
        }
        if (chunks.isEmpty()) {
            throw new IllegalArgumentException("WAV data chunk is missing");
        }
        for (DataChunk chunk : chunks) {
            if (chunk.size() % blockAlign != 0) {
                throw new IllegalArgumentException("WAV data chunk ends in an incomplete PCM frame");
            }
        }
        return new WavLayout(List.copyOf(chunks), sampleWidth, blockAlign);
    }

    private static long readSample(byte[] data, int at, int width) {
        long value = 0;
        for (int index = width - 1; index >= 0; index--) {
            value = (value << 8) | Byte.toUnsignedLong(data[at + index]);
        }
        if (width > 1 && (value & (1L << (width * 8 - 1))) != 0) {
            value -= 1L << (width * 8);
        }
        return value;
    }

    private static boolean ascii(byte[] data, int at, String value) {
        for (int index = 0; index < value.length(); index++) {
            if (data[at + index] != (byte) value.charAt(index)) {
                return false;
            }
        }
        return true;
    }

    private static int uint16(byte[] data, int at) {
        return Byte.toUnsignedInt(data[at]) | (Byte.toUnsignedInt(data[at + 1]) << 8);
    }

    private static long uint32(byte[] data, int at) {
        return Integer.toUnsignedLong(ByteBuffer.wrap(data, at, 4).order(ByteOrder.LITTLE_ENDIAN).getInt());
    }

    private static double round(double value, int places) {
        double factor = Math.pow(10, places);
        return Math.round(value * factor) / factor;
    }

    private record DataChunk(int offset, int size) {}
    private record WavLayout(List<DataChunk> chunks, int sampleWidth, int blockAlign) {
        long samples() {
            return chunks.stream().mapToLong(chunk -> chunk.size() / sampleWidth).sum();
        }
    }

    private static final class Carrier {
        private final byte[] audio;
        private final WavLayout layout;
        private int dataChunkIndex;
        private int frameOffset;
        private int sampleOffset;

        private Carrier(byte[] audio, WavLayout layout) {
            this.audio = audio;
            this.layout = layout;
            this.frameOffset = layout.chunks().isEmpty() ? 0 : layout.chunks().get(0).offset();
        }

        byte[] read(int count) {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            int current = 0;
            int bits = 0;
            while (output.size() < count && dataChunkIndex < layout.chunks().size()) {
                DataChunk chunk = layout.chunks().get(dataChunkIndex);
                int end = chunk.offset() + chunk.size();
                if (frameOffset >= end) {
                    dataChunkIndex++;
                    if (dataChunkIndex < layout.chunks().size()) {
                        frameOffset = layout.chunks().get(dataChunkIndex).offset();
                        sampleOffset = 0;
                    }
                    continue;
                }
                int sample = frameOffset + sampleOffset;
                current = (current << 1) | (audio[sample] & 1);
                bits++;
                sampleOffset += layout.sampleWidth();
                if (sampleOffset >= layout.blockAlign()) {
                    frameOffset += layout.blockAlign();
                    sampleOffset = 0;
                }
                if (bits == 8) {
                    output.write(current);
                    current = 0;
                    bits = 0;
                }
            }
            return output.toByteArray();
        }
    }
}
