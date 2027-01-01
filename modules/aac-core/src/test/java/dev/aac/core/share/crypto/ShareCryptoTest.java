package dev.aac.core.share.crypto;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import javax.crypto.AEADBadTagException;
import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShareCryptoTest {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final byte[] DATA = "{\"size\":42}".getBytes(StandardCharsets.UTF_8);
    private static final int SALT_OFFSET = 6;
    private static final int NONCE_BYTES = 12;
    private static final int TAG_BYTES = 16;
    private final char[] password = randomChars(24);

    @AfterEach
    void clearPassword() {
        Arrays.fill(password, '\0');
    }

    @Test
    void roundTripsUnicodeTextAndPassword() throws GeneralSecurityException {
        byte[] text = "{\"label\":\"\u914d\u7f6e \u00e9 \ud83c\udf0d\"}".getBytes(StandardCharsets.UTF_8);
        password[0] = '\u96ea';
        Character.toChars(0x1f30d, password, 1);
        char[] copy = password.clone();
        try {
            String share = ShareCrypto.encrypt(text, password);
            assertTrue(share.matches("[A-Za-z0-9_-]+"));
            assertArrayEquals(text, ShareCrypto.decrypt(share, copy));
            assertTrue(Arrays.equals(copy, password));
        } finally {
            Arrays.fill(copy, '\0');
        }
    }

    @Test
    void generatesFreshSaltAndNonceEvenForEmptyPlaintext() throws GeneralSecurityException {
        String share = ShareCrypto.encrypt(new byte[0], password);
        byte[] first = decode(share);
        byte[] second = decode(ShareCrypto.encrypt(new byte[0], password));
        assertEquals(1, first[0]);
        assertEquals(ShareCrypto.DEFAULT_ITERATIONS, ByteBuffer.wrap(first).getInt(1));
        assertEquals(ShareCrypto.DEFAULT_SALT_BYTES, first[5]);
        int nonceOffset = SALT_OFFSET + first[5];
        int tagOffset = nonceOffset + NONCE_BYTES;
        assertEquals(tagOffset + TAG_BYTES, first.length);
        assertFalse(Arrays.equals(Arrays.copyOfRange(first, SALT_OFFSET, nonceOffset),
                Arrays.copyOfRange(second, SALT_OFFSET, nonceOffset)));
        assertFalse(Arrays.equals(Arrays.copyOfRange(first, nonceOffset, tagOffset),
                Arrays.copyOfRange(second, nonceOffset, tagOffset)));
        assertArrayEquals(new byte[0], ShareCrypto.decrypt(share, password));
    }

    @Test
    void v1InteroperatesWithJdkUsingFullHeaderAsAad() throws GeneralSecurityException {
        int iterations = ShareCrypto.MIN_ITERATIONS + 1;
        byte[] salt = new byte[32];
        RANDOM.nextBytes(salt);
        byte[] originalSalt = salt.clone();
        byte[] frame = decode(ShareCrypto.encrypt(DATA, password, iterations, salt));
        ByteBuffer header = ByteBuffer.wrap(frame);
        assertEquals(1, header.get());
        assertEquals(iterations, header.getInt());
        assertEquals(originalSalt.length, header.get());
        byte[] storedSalt = new byte[originalSalt.length];
        header.get(storedSalt);
        assertArrayEquals(originalSalt, storedSalt);
        byte[] nonce = new byte[12];
        header.get(nonce);

        PBEKeySpec spec = new PBEKeySpec(password, originalSalt, iterations, 256);
        byte[] key = null;
        try {
            key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, nonce));
            cipher.updateAAD(frame, 0, header.position());
            assertArrayEquals(DATA, cipher.doFinal(frame, header.position(), header.remaining()));
        } finally {
            spec.clearPassword();
            if (key != null) {
                Arrays.fill(key, (byte) 0);
            }
        }
    }

    @Test
    void rejectsWrongPasswordAndTamperingOfEveryAuthenticatedField() throws GeneralSecurityException {
        String share = ShareCrypto.encrypt(DATA, password);
        byte[] frame = decode(share);
        char[] other = password.clone();
        other[0] ^= 1;
        try {
            assertThrows(AEADBadTagException.class, () -> ShareCrypto.decrypt(share, other));
        } finally {
            Arrays.fill(other, '\0');
        }
        int nonceOffset = SALT_OFFSET + frame[5];
        int ciphertextOffset = nonceOffset + NONCE_BYTES;
        for (int offset : new int[] {4, 5, SALT_OFFSET, nonceOffset, ciphertextOffset, frame.length - 1}) {
            byte[] changed = frame.clone();
            changed[offset] ^= 1;
            assertThrows(AEADBadTagException.class, () -> ShareCrypto.decrypt(encode(changed), password),
                    "Changed byte at offset " + offset);
        }
        for (int length : new int[] {frame.length - 1, frame.length + 1}) {
            String changed = encode(Arrays.copyOf(frame, length));
            assertThrows(AEADBadTagException.class, () -> ShareCrypto.decrypt(changed, password));
        }
    }

    @Test
    void acceptsInclusiveLimitsAndBinaryData() throws GeneralSecurityException {
        char[] shortest = randomChars(1);
        char[] longest = randomChars(ShareCrypto.MAX_PASSWORD_CHARS);
        try {
            String small = ShareCrypto.encrypt(DATA, shortest, ShareCrypto.MIN_ITERATIONS,
                    ShareCrypto.MIN_SALT_BYTES);
            assertArrayEquals(DATA, ShareCrypto.decrypt(small, shortest));
            byte[] bytes = new byte[ShareCrypto.MAX_PLAINTEXT_BYTES];
            RANDOM.nextBytes(bytes);
            String large = ShareCrypto.encrypt(bytes, longest, ShareCrypto.MAX_ITERATIONS,
                    ShareCrypto.MAX_SALT_BYTES);
            assertEquals(ShareCrypto.MAX_SALT_BYTES, decode(large)[5]);
            assertArrayEquals(bytes, ShareCrypto.decrypt(large, longest));
        } finally {
            Arrays.fill(shortest, '\0');
            Arrays.fill(longest, '\0');
        }
    }

    @Test
    void boundsWorkFactorOnBothPaths() {
        for (int iterations : new int[] {Integer.MIN_VALUE, -1, 0, ShareCrypto.MIN_ITERATIONS - 1,
                ShareCrypto.MAX_ITERATIONS + 1, Integer.MAX_VALUE}) {
            assertThrows(IllegalArgumentException.class, () ->
                    ShareCrypto.encrypt(DATA, password, iterations, ShareCrypto.DEFAULT_SALT_BYTES));
            byte[] frame = emptyFrame();
            ByteBuffer.wrap(frame).putInt(1, iterations);
            assertThrows(IllegalArgumentException.class, () -> ShareCrypto.decrypt(encode(frame), password));
        }
    }

    @Test
    void boundsSaltBeforeAllocationOrKeyDerivation() {
        for (int length : new int[] {-1, 0, ShareCrypto.MIN_SALT_BYTES - 1,
                ShareCrypto.MAX_SALT_BYTES + 1, 255, Integer.MAX_VALUE}) {
            assertThrows(IllegalArgumentException.class, () ->
                    ShareCrypto.encrypt(DATA, password, ShareCrypto.DEFAULT_ITERATIONS, length));
            byte[] frame = Arrays.copyOf(emptyFrame(), 300);
            frame[5] = (byte) length;
            assertThrows(IllegalArgumentException.class, () -> ShareCrypto.decrypt(encode(frame), password));
        }
        for (byte[] salt : new byte[][] {null, new byte[ShareCrypto.MIN_SALT_BYTES - 1],
                new byte[ShareCrypto.MAX_SALT_BYTES + 1]}) {
            assertThrows(IllegalArgumentException.class, () ->
                    ShareCrypto.encrypt(DATA, password, ShareCrypto.DEFAULT_ITERATIONS, salt));
        }
    }

    @Test
    void rejectsInvalidPasswordsAndMissingData() {
        for (char[] invalid : new char[][] {null, new char[0], new char[ShareCrypto.MAX_PASSWORD_CHARS + 1],
                {Character.MIN_HIGH_SURROGATE}, {Character.MIN_LOW_SURROGATE}}) {
            assertThrows(IllegalArgumentException.class, () -> ShareCrypto.encrypt(DATA, invalid));
            assertThrows(IllegalArgumentException.class, () -> ShareCrypto.decrypt(encode(emptyFrame()), invalid));
        }
        assertThrows(IllegalArgumentException.class, () -> ShareCrypto.encrypt(null, password));
        assertThrows(IllegalArgumentException.class, () -> ShareCrypto.decrypt(null, password));
    }

    @Test
    void rejectsNoncanonicalOrMalformedBase64() {
        String encoded = encode(emptyFrame());
        String alternate = encoded.substring(0, encoded.length() - 1) + "B";
        assertArrayEquals(decode(encoded), decode(alternate));
        for (String bad : new String[] {"", "!", "A", encoded + "=", " " + encoded, encoded + "\n",
                alternate, encoded.substring(1) + "/"}) {
            assertThrows(IllegalArgumentException.class, () -> ShareCrypto.decrypt(bad, password));
        }
    }

    @Test
    void rejectsTruncationAndUnsupportedVersion() {
        byte[] frame = emptyFrame();
        for (int i = 0; i < frame.length; i++) {
            String truncated = encode(Arrays.copyOf(frame, i));
            assertThrows(IllegalArgumentException.class, () -> ShareCrypto.decrypt(truncated, password));
        }
        frame[5]++;
        assertThrows(IllegalArgumentException.class, () -> ShareCrypto.decrypt(encode(frame), password));
        frame[5]--;
        frame[0]++;
        assertThrows(IllegalArgumentException.class, () -> ShareCrypto.decrypt(encode(frame), password));
    }

    @Test
    void boundsBothEncodedAndDecodedSizes() {
        int tooLarge = ShareCrypto.MAX_PLAINTEXT_BYTES + 1;
        assertThrows(IllegalArgumentException.class, () -> ShareCrypto.encrypt(new byte[tooLarge], password));
        byte[] frame = emptyFrame();
        String oversizedBody = encode(Arrays.copyOf(frame, frame.length + tooLarge));
        assertThrows(IllegalArgumentException.class, () -> ShareCrypto.decrypt(oversizedBody, password));
        String oversizedShare = encode(Arrays.copyOf(frame, frame.length + tooLarge + ShareCrypto.MAX_SALT_BYTES));
        assertThrows(IllegalArgumentException.class, () -> ShareCrypto.decrypt(oversizedShare, password));
    }

    private static byte[] emptyFrame() {
        return ByteBuffer.allocate(SALT_OFFSET + ShareCrypto.MIN_SALT_BYTES + NONCE_BYTES + TAG_BYTES)
                .put((byte) 1).putInt(ShareCrypto.MIN_ITERATIONS).put((byte) ShareCrypto.MIN_SALT_BYTES).array();
    }

    private static String encode(byte[] frame) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(frame);
    }

    private static byte[] decode(String encoded) {
        return Base64.getUrlDecoder().decode(encoded);
    }

    private static char[] randomChars(int length) {
        char[] chars = new char[length];
        for (int i = 0; i < length; i++) {
            chars[i] = (char) ('!' + RANDOM.nextInt(94));
        }
        return chars;
    }
}
