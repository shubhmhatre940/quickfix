package com.quickfix.shared.storage;

import com.quickfix.shared.config.QuickFixStorageProperties;
import com.quickfix.shared.error.ApiException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/**
 * Local filesystem adapter implementing {@link PrivateObjectStorage} for development and automated tests.
 * Validates MIME allowlist, magic bytes, file size limits, and prevents path traversal.
 */
@Component
public class LocalFilesystemObjectStorage implements PrivateObjectStorage {

    private static final Set<String> ALLOWED_CONTENT_TYPES =
            Set.of("image/jpeg", "image/png", "image/webp", "application/pdf");

    private static final Set<String> BOOKING_MEDIA_VIDEO_TYPES = Set.of("video/mp4", "video/3gpp");

    private static final Map<String, String> EXTENSIONS = Map.of(
            "image/jpeg", ".jpg",
            "image/png", ".png",
            "image/webp", ".webp",
            "application/pdf", ".pdf",
            "video/mp4", ".mp4",
            "video/3gpp", ".3gp");

    private final Path rootPath;
    private final long maxFileSizeBytes;

    public LocalFilesystemObjectStorage(QuickFixStorageProperties properties) {
        this.rootPath = Path.of(properties.localRoot()).toAbsolutePath().normalize();
        this.maxFileSizeBytes = properties.maxFileSizeBytes();
    }

    @Override
    public StoredObjectRef store(String namespace, String contentType, byte[] content) {
        if (namespace == null || !namespace.matches("^[a-z0-9-]+$")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_STORAGE_NAMESPACE", "Invalid storage namespace");
        }
        String normalizedType = contentType == null ? "" : contentType.toLowerCase();
        boolean allowed = ALLOWED_CONTENT_TYPES.contains(normalizedType)
                || ("booking-media".equals(namespace) && BOOKING_MEDIA_VIDEO_TYPES.contains(normalizedType));
        if (!allowed) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "UNSUPPORTED_FILE_TYPE",
                    "Unsupported file content type for namespace " + namespace);
        }
        if (content == null || content.length == 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "EMPTY_FILE", "Uploaded file must not be empty");
        }
        if (content.length > maxFileSizeBytes) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "FILE_TOO_LARGE",
                    "Uploaded file exceeds maximum allowed size of " + (maxFileSizeBytes / (1024 * 1024)) + " MB");
        }
        if (!matchesMagicBytes(normalizedType, content)) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "INVALID_FILE_SIGNATURE",
                    "File contents do not match declared content type " + normalizedType);
        }

        String storageKey = namespace + "/" + UUID.randomUUID() + EXTENSIONS.get(normalizedType);
        Path target = resolveSafePath(storageKey);
        try {
            Files.createDirectories(target.getParent());
            Files.write(target, content);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to persist private object", ex);
        }
        return new StoredObjectRef(storageKey, content.length, sha256Hex(content));
    }

    @Override
    public byte[] load(String storageKey) {
        Path target = resolveSafePath(storageKey);
        if (!Files.exists(target) || !Files.isRegularFile(target)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "DOCUMENT_FILE_NOT_FOUND", "Stored document file not found");
        }
        try {
            return Files.readAllBytes(target);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to read private object", ex);
        }
    }

    @Override
    public void delete(String storageKey) {
        Path target = resolveSafePath(storageKey);
        try {
            Files.deleteIfExists(target);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to delete private object", ex);
        }
    }

    private Path resolveSafePath(String storageKey) {
        if (storageKey == null || storageKey.isBlank() || storageKey.contains("..")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_STORAGE_KEY", "Invalid storage key");
        }
        Path resolved = rootPath.resolve(storageKey).normalize();
        if (!resolved.startsWith(rootPath)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_STORAGE_KEY", "Path escapes storage root");
        }
        return resolved;
    }

    private boolean matchesMagicBytes(String contentType, byte[] data) {
        return switch (contentType) {
            case "image/jpeg" -> data.length >= 3
                    && (data[0] & 0xFF) == 0xFF
                    && (data[1] & 0xFF) == 0xD8
                    && (data[2] & 0xFF) == 0xFF;
            case "image/png" -> data.length >= 8
                    && (data[0] & 0xFF) == 0x89
                    && data[1] == 0x50
                    && data[2] == 0x4E
                    && data[3] == 0x47
                    && data[4] == 0x0D
                    && data[5] == 0x0A
                    && data[6] == 0x1A
                    && data[7] == 0x0A;
            case "image/webp" -> data.length >= 12
                    && data[0] == 'R'
                    && data[1] == 'I'
                    && data[2] == 'F'
                    && data[3] == 'F'
                    && data[8] == 'W'
                    && data[9] == 'E'
                    && data[10] == 'B'
                    && data[11] == 'P';
            case "application/pdf" -> data.length >= 5
                    && data[0] == '%'
                    && data[1] == 'P'
                    && data[2] == 'D'
                    && data[3] == 'F'
                    && data[4] == '-';
            case "video/mp4", "video/3gpp" -> data.length >= 12
                    && data[4] == 'f'
                    && data[5] == 't'
                    && data[6] == 'y'
                    && data[7] == 'p';
            default -> false;
        };
    }

    private String sha256Hex(byte[] data) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(data));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }
}
