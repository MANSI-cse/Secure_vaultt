package com.securevault;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.securevault.model.VaultUser;
import com.securevault.repository.UserRepository;
import com.securevault.security.JwtService;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.springframework.mock.web.MockMultipartFile;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = {
        "securevault.jwt-secret=integration-test-jwt-secret-with-at-least-32-bytes",
        "securevault.aes-secret=0123456789abcdef0123456789abcdef",
        "securevault.mock-email=true",
        "securevault.socket-enabled=false",
        "securevault.upload-dir=target/test-uploads"
})
@AutoConfigureMockMvc
class ApiContractTest {
    @Autowired private MockMvc mvc;
    @Autowired private UserRepository users;
    @Autowired private PasswordEncoder passwords;
    @Autowired private JwtService jwt;
    @Autowired private ObjectMapper mapper;

    @Test
    void authRegistrationPreservesStatusAndJsonShape() throws Exception {
        mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsBytes(
                                java.util.Map.of("email", "api-user@example.test", "password", "password-123"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.msg").value("Registration successful! Please login."));
    }

    @Test
    void protectedApisReturnRouteSpecificUnauthorizedBodiesAndCors() throws Exception {
        mvc.perform(post("/api/crypto/encrypt")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"hello\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.msg").value("Not authorized"));

        mvc.perform(get("/api/ai/health"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Authentication required"));

        String id = UUID.randomUUID().toString().replace("-", "").substring(0, 24);
        VaultUser user = new VaultUser(id, "cors-" + id + "@example.test",
                passwords.encode("password-123"), "127.0.0.1");
        users.saveIfEmailAvailable(user);
        mvc.perform(get("/api/logs")
                        .header("Origin", "http://localhost:3000")
                        .header("Authorization", "Bearer " + jwt.createToken(user)))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:3000"))
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    void authenticatedCryptoAndDnaRoutesPreserveResponseFields() throws Exception {
        String token = tokenFor("crypto");
        var encrypted = mvc.perform(post("/api/crypto/encrypt")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"round-trip café\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.qrCode").value(org.hamcrest.Matchers.startsWith("data:image/png;base64,")))
                .andReturn();
        String encryptedData = mapper.readTree(encrypted.getResponse().getContentAsString())
                .get("encryptedData").asText();
        mvc.perform(post("/api/crypto/decrypt")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsBytes(java.util.Map.of("encryptedData", encryptedData))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.decryptedData").value("round-trip café"));

        String dna = mvc.perform(multipart("/api/stego/dna-encode")
                        .header("Authorization", "Bearer " + token)
                        .param("message", "DNA café")
                        .param("password", "correct-password"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dna_sequence").exists())
                .andReturn().getResponse().getContentAsString();
        String sequence = mapper.readTree(dna).get("dna_sequence").asText();
        mvc.perform(multipart("/api/stego/dna-decode")
                        .header("Authorization", "Bearer " + token)
                        .param("dna_sequence", sequence)
                        .param("password", "correct-password"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("DNA café"));
    }

    @Test
    void audioUploadDownloadAndEmotionUnavailableStatusesArePreserved() throws Exception {
        String token = tokenFor("audio");
        MockMultipartFile source = new MockMultipartFile("audio", "carrier.wav",
                "audio/wav", pcmWav(4096));
        String encoded = mvc.perform(multipart("/api/stego/audio-encode")
                        .file(source)
                        .param("message", "API round trip")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.metrics.bits_embedded").exists())
                .andExpect(jsonPath("$.encoded_audio_url").exists())
                .andReturn().getResponse().getContentAsString();
        String downloadPath = mapper.readTree(encoded).get("encoded_audio_url").asText();
        byte[] encodedWav = mvc.perform(get(downloadPath).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        mvc.perform(multipart("/api/stego/audio-decode")
                        .file(new MockMultipartFile("audio", "encoded.wav", "audio/wav", encodedWav))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("API round trip"));
        mvc.perform(multipart("/api/ai/emotion")
                        .file(new MockMultipartFile("audio", "input.wav", "audio/wav", pcmWav(4096)))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.error").value(
                        "Emotion model is not trained; no compatible model is installed"));
    }

    private String tokenFor(String suffix) {
        String id = UUID.randomUUID().toString().replace("-", "").substring(0, 24);
        VaultUser user = new VaultUser(id, suffix + "-" + id + "@example.test",
                passwords.encode("password-123"), "127.0.0.1");
        users.saveIfEmailAvailable(user);
        return jwt.createToken(user);
    }

    private static byte[] pcmWav(int samples) {
        ByteArrayOutputStream chunks = new ByteArrayOutputStream();
        chunk(chunks, "fmt ", new byte[] {1, 0, 1, 0, 0x40, 0x1f, 0, 0,
                0x40, 0x1f, 0, 0, 1, 0, 8, 0});
        chunk(chunks, "data", new byte[samples]);
        ByteArrayOutputStream wav = new ByteArrayOutputStream();
        wav.writeBytes("RIFF".getBytes(StandardCharsets.US_ASCII));
        wav.writeBytes(le32(chunks.size() + 4));
        wav.writeBytes("WAVE".getBytes(StandardCharsets.US_ASCII));
        wav.writeBytes(chunks.toByteArray());
        return wav.toByteArray();
    }

    private static void chunk(ByteArrayOutputStream out, String name, byte[] content) {
        out.writeBytes(name.getBytes(StandardCharsets.US_ASCII));
        out.writeBytes(le32(content.length));
        out.writeBytes(content);
        if ((content.length & 1) != 0) {
            out.write(0);
        }
    }

    private static byte[] le32(int value) {
        return ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(value).array();
    }
}
