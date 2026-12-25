package com.securevault.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class ImageStegoServiceTest {
    @Test
    void appendsAndExtractsTheExistingImageMarker() throws Exception {
        BufferedImage image = new BufferedImage(8, 8, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ImageIO.write(image, "png", bytes);
        ImageStegoService service = new ImageStegoService();

        byte[] encoded = service.hide(bytes.toByteArray(), "secret marker");

        assertEquals("secret marker", service.extract(encoded));
    }
}
