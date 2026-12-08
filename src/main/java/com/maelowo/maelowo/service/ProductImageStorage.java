package com.maelowo.maelowo.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

@Component
public class ProductImageStorage {

    private static final String PUBLIC_PATH = "/uploads/products/";
    private static final long MAX_IMAGE_BYTES = 5L * 1024 * 1024;
    private static final long MAX_IMAGE_PIXELS = 40_000_000L;

    private final Path uploadDirectory;

    public ProductImageStorage(@Value("${maelowo.upload-dir:uploads/products}") String uploadDirectory) {
        this.uploadDirectory = Path.of(uploadDirectory).toAbsolutePath().normalize();
    }

    public String store(MultipartFile image) throws IOException {
        if (image == null || image.isEmpty()) {
            return null;
        }
        if (image.getSize() > MAX_IMAGE_BYTES) {
            throw new IllegalArgumentException("Images must be 5 MB or smaller.");
        }

        String extension = switch (image.getContentType() == null ? "" : image.getContentType()) {
            case "image/jpeg" -> ".jpg";
            case "image/png" -> ".png";
            default -> throw new IllegalArgumentException("Choose a JPEG or PNG image.");
        };

        BufferedImage decodedImage;
        try (var input = image.getInputStream()) {
            decodedImage = ImageIO.read(input);
        }
        if (decodedImage == null
                || decodedImage.getWidth() < 1
                || decodedImage.getHeight() < 1
                || (long) decodedImage.getWidth() * decodedImage.getHeight() > MAX_IMAGE_PIXELS) {
            throw new IllegalArgumentException("The selected file is not a supported image.");
        }

        Files.createDirectories(uploadDirectory);
        String filename = UUID.randomUUID() + extension;
        Path destination = uploadDirectory.resolve(filename).normalize();
        if (!destination.startsWith(uploadDirectory)) {
            throw new IOException("Could not create a safe image path.");
        }
        try (var input = image.getInputStream()) {
            Files.copy(input, destination);
        } catch (IOException ex) {
            try {
                Files.deleteIfExists(destination);
            } catch (IOException cleanupException) {
                ex.addSuppressed(cleanupException);
            }
            throw ex;
        }
        return PUBLIC_PATH + filename;
    }

    public void delete(String imageUrl) throws IOException {
        if (imageUrl == null || !imageUrl.startsWith(PUBLIC_PATH)) {
            return;
        }
        String filename = imageUrl.substring(PUBLIC_PATH.length());
        if (filename.isBlank()) {
            throw new IOException("Could not remove an image without a filename.");
        }
        Path imagePath = uploadDirectory.resolve(filename).normalize();
        if (!imagePath.startsWith(uploadDirectory) || imagePath.equals(uploadDirectory)) {
            throw new IOException("Could not remove an image outside the upload directory.");
        }
        Files.deleteIfExists(imagePath);
    }

    public String getResourceLocation() {
        String location = uploadDirectory.toUri().toString();
        return location.endsWith("/") ? location : location + "/";
    }
}
