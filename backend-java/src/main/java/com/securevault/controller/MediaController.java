package com.securevault.controller;

import com.securevault.service.AudioLsbService;
import com.securevault.service.DnaCryptoService;
import com.securevault.service.ImageStegoService;
import com.securevault.service.UltrasonicService;
import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api")
public class MediaController {
    private final AudioLsbService audioLsb;
    private final DnaCryptoService dna;
    private final UltrasonicService ultrasonic;
    private final ImageStegoService imageStego;
    private final Path uploadDirectory;

    public MediaController(
            AudioLsbService audioLsb,
            DnaCryptoService dna,
            UltrasonicService ultrasonic,
            ImageStegoService imageStego,
            @Value("${securevault.upload-dir:uploads}") String uploadDirectory) {
        this.audioLsb = audioLsb;
        this.dna = dna;
        this.ultrasonic = ultrasonic;
        this.imageStego = imageStego;
        this.uploadDirectory = Path.of(uploadDirectory).toAbsolutePath().normalize();
    }

    @PostConstruct
    void createUploadDirectory() throws IOException {
        Files.createDirectories(uploadDirectory);
    }

    @GetMapping("/ai/health")
    Map<String, String> health(@AuthenticationPrincipal Object ignored) {
        return Map.of("status", "healthy", "service", "SecureVault audio and DNA service");
    }

    @PostMapping("/stego/audio-encode")
    ResponseEntity<?> audioEncode(
            @RequestParam(value = "audio", required = false) MultipartFile audio,
            @RequestParam(value = "message", required = false) String message) {
        if (audio == null || message == null) {
            return mediaError(HttpStatus.BAD_REQUEST, "Audio file and message are required");
        }
        try {
            AudioLsbService.Encoded encoded = audioLsb.encode(audio.getBytes(), message);
            String filename = "stego_" + UUID.randomUUID().toString().replace("-", "") + ".wav";
            Files.write(uploadDirectory.resolve(filename), encoded.wav());
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "metrics", encoded.metrics(),
                    "encoded_audio_url", "/api/stego/download/" + filename));
        } catch (IllegalArgumentException exception) {
            return mediaError(HttpStatus.BAD_REQUEST, exception.getMessage());
        } catch (IOException exception) {
            return mediaError(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Could not process audio file: " + exception.getMessage());
        }
    }

    @PostMapping("/stego/audio-decode")
    ResponseEntity<?> audioDecode(@RequestParam(value = "audio", required = false) MultipartFile audio) {
        if (audio == null) {
            return mediaError(HttpStatus.BAD_REQUEST, "Audio file is required");
        }
        try {
            return ResponseEntity.ok(Map.of("success", true, "message", audioLsb.decode(audio.getBytes())));
        } catch (IllegalArgumentException exception) {
            return mediaError(HttpStatus.BAD_REQUEST, exception.getMessage());
        } catch (IOException exception) {
            return mediaError(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Could not process audio file: " + exception.getMessage());
        }
    }

    @PostMapping("/stego/dna-encode")
    ResponseEntity<?> dnaEncode(
            @RequestParam(value = "message", required = false) String message,
            @RequestParam(value = "password", required = false) String password) {
        try {
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "dna_sequence", dna.encode(message == null ? "" : message, password == null ? "" : password)));
        } catch (IllegalArgumentException exception) {
            return mediaError(HttpStatus.BAD_REQUEST, exception.getMessage());
        }
    }

    @PostMapping("/stego/dna-decode")
    ResponseEntity<?> dnaDecode(
            @RequestParam(value = "dna_sequence", required = false) String sequence,
            @RequestParam(value = "password", required = false) String password) {
        try {
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", dna.decode(sequence == null ? "" : sequence, password == null ? "" : password)));
        } catch (IllegalArgumentException exception) {
            return mediaError(HttpStatus.BAD_REQUEST, exception.getMessage());
        }
    }

    @PostMapping("/stego/ultrasonic-encode")
    ResponseEntity<?> ultrasonicEncode(
            @RequestParam(value = "audio", required = false) MultipartFile audio,
            @RequestParam(value = "message", required = false) String message) {
        if (audio == null) {
            return mediaError(HttpStatus.BAD_REQUEST, "An audio file is required");
        }
        try {
            byte[] encoded = ultrasonic.encode(audio.getBytes(), message == null ? "" : message);
            String filename = "ultra_" + UUID.randomUUID().toString().replace("-", "") + ".wav";
            Files.write(uploadDirectory.resolve(filename), encoded);
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "encoded_audio_url", "/api/stego/download/" + filename));
        } catch (IllegalArgumentException exception) {
            return mediaError(HttpStatus.BAD_REQUEST, exception.getMessage());
        } catch (IOException exception) {
            return mediaError(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Could not process audio file: " + exception.getMessage());
        }
    }

    @PostMapping("/stego/ultrasonic-decode")
    ResponseEntity<?> ultrasonicDecode(@RequestParam(value = "audio", required = false) MultipartFile audio) {
        if (audio == null) {
            return mediaError(HttpStatus.BAD_REQUEST, "An audio file is required");
        }
        try {
            return ResponseEntity.ok(Map.of("success", true, "message", ultrasonic.decode(audio.getBytes())));
        } catch (IllegalArgumentException exception) {
            return mediaError(HttpStatus.BAD_REQUEST, exception.getMessage());
        } catch (IOException exception) {
            return mediaError(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Could not process audio file: " + exception.getMessage());
        }
    }

    @PostMapping("/ai/emotion")
    ResponseEntity<?> emotion(@RequestParam(value = "audio", required = false) MultipartFile audio) {
        if (audio == null) {
            return mediaError(HttpStatus.BAD_REQUEST, "An audio file is required");
        }
        return mediaError(HttpStatus.SERVICE_UNAVAILABLE,
                "Emotion model is not trained; no compatible model is installed");
    }

    @GetMapping("/stego/download/{filename}")
    ResponseEntity<Resource> download(@PathVariable String filename) throws IOException {
        if (!filename.matches("[A-Za-z0-9_.-]+")) {
            return ResponseEntity.notFound().build();
        }
        Path file = uploadDirectory.resolve(filename).normalize();
        if (!file.startsWith(uploadDirectory) || !Files.isRegularFile(file)) {
            return ResponseEntity.notFound().build();
        }
        byte[] content = Files.readAllBytes(file);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(filename).build().toString())
                .body(new ByteArrayResource(content));
    }

    @PostMapping("/stego/hide")
    ResponseEntity<?> hideImage(
            @RequestParam(value = "image", required = false) MultipartFile image,
            @RequestParam(value = "message", required = false) String message) {
        if (image == null || message == null || message.isEmpty()) {
            return imageError(HttpStatus.BAD_REQUEST, "Image and message are required");
        }
        try {
            byte[] output = imageStego.hide(image.getBytes(), message);
            String name = safeFilename(image.getOriginalFilename());
            String filename = UUID.randomUUID() + "-" + name + "-stego.png";
            return ResponseEntity.ok()
                    .contentType(MediaType.IMAGE_PNG)
                    .header(HttpHeaders.CONTENT_DISPOSITION,
                            ContentDisposition.attachment().filename(filename).build().toString())
                    .body(new ByteArrayResource(output));
        } catch (IOException exception) {
            return imageError(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to hide message");
        }
    }

    @PostMapping("/stego/extract")
    ResponseEntity<?> extractImage(@RequestParam(value = "image", required = false) MultipartFile image) {
        if (image == null) {
            return imageError(HttpStatus.BAD_REQUEST, "Image is required");
        }
        try {
            return ResponseEntity.ok(Map.of("success", true, "message", imageStego.extract(image.getBytes())));
        } catch (IOException exception) {
            return imageError(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to extract message");
        }
    }

    private static ResponseEntity<Map<String, Object>> mediaError(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(Map.of("error", message));
    }

    private static ResponseEntity<Map<String, Object>> imageError(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(Map.of("success", false, "msg", message));
    }

    private static String safeFilename(String input) {
        String basename = input == null ? "upload" : input.replace('\\', '/');
        basename = basename.substring(basename.lastIndexOf('/') + 1);
        String safe = basename.replaceAll("[^\\w.-]", "_").replaceFirst("^\\.+", "");
        return safe.isEmpty() ? "upload" : safe;
    }
}
