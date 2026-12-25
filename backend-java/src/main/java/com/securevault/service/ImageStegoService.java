package com.securevault.service;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;
import org.springframework.stereotype.Service;

@Service
public class ImageStegoService {
    private static final Pattern MARKER = Pattern.compile("\\|\\|\\|\\|STEGO:(.*?):::\\|", Pattern.DOTALL);

    public byte[] hide(byte[] imageBytes, String message) throws IOException {
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(imageBytes));
        if (image == null) {
            throw new IOException("Unsupported image data");
        }
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        if (!ImageIO.write(image, "png", png)) {
            throw new IOException("Could not encode image as PNG");
        }
        png.write(("||||STEGO:" + message + ":::|").getBytes(StandardCharsets.UTF_8));
        return png.toByteArray();
    }

    public String extract(byte[] imageBytes) {
        Matcher matcher = MARKER.matcher(new String(imageBytes, StandardCharsets.UTF_8));
        return matcher.find() ? matcher.group(1) : "No hidden message found";
    }
}
