package com.inetz.googlesheetleadsync.utils;

import org.springframework.http.HttpStatus;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.Locale;

public final class EmailImageAttachment {

    private static final byte[] PNG_SIGNATURE = {
        (byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a
    };
    private static final byte[] JPEG_SIGNATURE = {(byte) 0xff, (byte) 0xd8, (byte) 0xff};
    private static final byte[] PDF_SIGNATURE = {'%', 'P', 'D', 'F', '-'};

    private EmailImageAttachment() {}

    public static String filename(MultipartFile file) {
        String filename = file.getOriginalFilename();
        if (filename == null || filename.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Attachment filename is required");
        }
        filename = filename.replace('\\', '/');
        filename = filename.substring(filename.lastIndexOf('/') + 1);
        if (filename.isBlank() || filename.length() > 255 || filename.chars().anyMatch(Character::isISOControl)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid attachment filename");
        }
        return filename;
    }

    public static String contentType(String filename) {
        String lower = filename.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".png")) {
            return "image/png";
        }
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) {
            return "image/jpeg";
        }
        return null;
    }

    public static void validate(MultipartFile file, String contentType) {
        if (contentType == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Image must be JPG or PNG");
        }
        byte[] signature = "image/png".equals(contentType) ? PNG_SIGNATURE : JPEG_SIGNATURE;
        validateSignature(file, signature);
    }

    public static void validatePdf(MultipartFile file) {
        validateSignature(file, PDF_SIGNATURE);
    }

    private static void validateSignature(MultipartFile file, byte[] signature) {
        try (InputStream input = file.getInputStream()) {
            if (!Arrays.equals(signature, input.readNBytes(signature.length))) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "File does not match its extension");
            }
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Could not read attachment", ex);
        }
    }
}
