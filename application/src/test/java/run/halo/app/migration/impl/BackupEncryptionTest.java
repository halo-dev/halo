package run.halo.app.migration.impl;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

class BackupEncryptionTest {

    private static final String PASSWORD = "secret";

    @Test
    void shouldDecryptWithoutBufferingEntireStream() throws IOException {
        var plaintext = new byte[1024 * 1024];
        for (int i = 0; i < plaintext.length; i++) {
            plaintext[i] = (byte) i;
        }
        var encrypted = encrypt(plaintext);
        var header = Arrays.copyOf(encrypted, BackupEncryption.HEADER_LENGTH);
        var countingInput = new CountingInputStream(new ByteArrayInputStream(
                encrypted, BackupEncryption.HEADER_LENGTH, encrypted.length - BackupEncryption.HEADER_LENGTH));

        try (var input = BackupEncryption.decrypt(countingInput, header, PASSWORD)) {
            assertEquals(plaintext[0], input.read());
            assertTrue(
                    countingInput.getBytesRead() < plaintext.length,
                    "Decryption should not consume the entire ciphertext before returning plaintext");
            assertArrayEquals(Arrays.copyOfRange(plaintext, 1, plaintext.length), input.readAllBytes());
        }
    }

    @Test
    void shouldRejectTamperedCiphertext() throws IOException {
        var encrypted = encrypt("halo".getBytes(UTF_8));
        encrypted[encrypted.length - 1] ^= 1;
        var header = Arrays.copyOf(encrypted, BackupEncryption.HEADER_LENGTH);
        var input = new ByteArrayInputStream(
                encrypted, BackupEncryption.HEADER_LENGTH, encrypted.length - BackupEncryption.HEADER_LENGTH);

        assertThrows(IOException.class, () -> {
            try (var decrypted = BackupEncryption.decrypt(input, header, PASSWORD)) {
                decrypted.readAllBytes();
            }
        });
    }

    private static byte[] encrypt(byte[] plaintext) throws IOException {
        var output = new ByteArrayOutputStream();
        try (var encrypted = BackupEncryption.encrypt(output, PASSWORD)) {
            encrypted.write(plaintext);
        }
        return output.toByteArray();
    }

    private static class CountingInputStream extends FilterInputStream {

        private long bytesRead;

        CountingInputStream(InputStream input) {
            super(input);
        }

        @Override
        public int read() throws IOException {
            var read = super.read();
            if (read != -1) {
                bytesRead++;
            }
            return read;
        }

        @Override
        public int read(byte[] buffer, int offset, int length) throws IOException {
            var read = super.read(buffer, offset, length);
            if (read != -1) {
                bytesRead += read;
            }
            return read;
        }

        long getBytesRead() {
            return bytesRead;
        }
    }
}
