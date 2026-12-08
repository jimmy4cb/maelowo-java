package com.maelowo.maelowo.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProductImageStorageTests {

    @TempDir
    Path temporaryDirectory;

    @Test
    void storesAndDeletesValidatedImage() throws IOException {
        ProductImageStorage storage = new ProductImageStorage(temporaryDirectory.toString());
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), "png", bytes);
        MockMultipartFile image = new MockMultipartFile(
                "image", "product.png", "image/png", bytes.toByteArray());

        String imageUrl = storage.store(image);
        Path storedFile = temporaryDirectory.resolve(Path.of(imageUrl).getFileName());

        assertTrue(Files.exists(storedFile));
        storage.delete(imageUrl);
        assertFalse(Files.exists(storedFile));
    }

    @Test
    void rejectsUnsupportedContentAndTraversalPaths() {
        ProductImageStorage storage = new ProductImageStorage(temporaryDirectory.toString());
        MockMultipartFile unsupported = new MockMultipartFile(
                "image", "image.svg", "image/svg+xml", "<svg/>".getBytes());
        MockMultipartFile invalidPng = new MockMultipartFile(
                "image", "image.png", "image/png", "not an image".getBytes());

        assertThrows(IllegalArgumentException.class, () -> storage.store(unsupported));
        assertThrows(IllegalArgumentException.class, () -> storage.store(invalidPng));
        assertThrows(IOException.class, () -> storage.delete("/uploads/products/../outside.png"));
        assertThrows(IOException.class, () -> storage.delete("/uploads/products/"));
    }
}
