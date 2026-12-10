package com.quickfix.shared.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.quickfix.shared.config.QuickFixStorageProperties;
import com.quickfix.shared.error.ApiException;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LocalFilesystemObjectStorageTest {

    private static final byte[] VALID_PNG =
            new byte[] {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00};

    @TempDir
    Path tempDir;

    @Test
    void storesLoadsAndValidatesMagicBytesSizeAndPathSafety() {
        LocalFilesystemObjectStorage storage =
                new LocalFilesystemObjectStorage(new QuickFixStorageProperties(tempDir.toString(), 1024));

        StoredObjectRef ref = storage.store("tech-docs", "image/png", VALID_PNG);
        assertThat(ref.storageKey()).startsWith("tech-docs/").endsWith(".png");
        assertThat(ref.sizeBytes()).isEqualTo(VALID_PNG.length);
        assertThat(ref.sha256Checksum()).hasSize(64);
        assertThat(storage.load(ref.storageKey())).isEqualTo(VALID_PNG);

        // Spoofed magic bytes rejected
        assertThatThrownBy(() -> storage.store("tech-docs", "image/jpeg", "not-a-jpeg".getBytes()))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getCode()).isEqualTo("INVALID_FILE_SIGNATURE"));

        // Disallowed MIME type rejected
        assertThatThrownBy(() -> storage.store("tech-docs", "text/plain", "hello".getBytes()))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getCode()).isEqualTo("UNSUPPORTED_FILE_TYPE"));

        // Oversized file rejected
        byte[] oversized = new byte[2048];
        System.arraycopy(VALID_PNG, 0, oversized, 0, VALID_PNG.length);
        assertThatThrownBy(() -> storage.store("tech-docs", "image/png", oversized))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getCode()).isEqualTo("FILE_TOO_LARGE"));

        // Path traversal rejected
        assertThatThrownBy(() -> storage.load("../outside.txt"))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getCode()).isEqualTo("INVALID_STORAGE_KEY"));
    }
}
