package dev.aac.core.share.crypto;

import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import javax.crypto.AEADBadTagException;
import javax.crypto.BadPaddingException;
import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/** Password-based encryption of bounded, self-contained configuration shares. */
public final class ShareCrypto {
    public static final int DEFAULT_ITERATIONS = 600_000;
    public static final int MIN_ITERATIONS = 600_000;
    public static final int MAX_ITERATIONS = 2_000_000;
    public static final int DEFAULT_SALT_BYTES = 16;
    public static final int MIN_SALT_BYTES = 16;
    public static final int MAX_SALT_BYTES = 64;
    public static final int MAX_PLAINTEXT_BYTES = 1 << 20;
    public static final int MAX_PASSWORD_CHARS = 1024;

    private static final byte VERSION = 1;
    private static final int KEY_BITS = 256;
    private static final int NONCE_BYTES = 12;
    private static final int TAG_BYTES = 16;
    private static final int PREFIX_BYTES = 1 + Integer.BYTES + 1;
    private static final int OVERHEAD = PREFIX_BYTES + NONCE_BYTES + TAG_BYTES;
    private static final int MAX_ENCODED_CHARS =
            ((OVERHEAD + MAX_SALT_BYTES + MAX_PLAINTEXT_BYTES) * 4 + 2) / 3;
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();

    private ShareCrypto() {
    }

    /**
     * Encrypts with fresh random salt and nonce using the default work factor.
     *
     * @param plaintext serialized configuration, up to 1 MiB
     * @param password nonempty caller-owned password
     * @return an unpadded Base64url share
     * @throws IllegalArgumentException for invalid input
     * @throws GeneralSecurityException if the cryptographic provider fails
     */
    public static String encrypt(byte[] plaintext, char[] password) throws GeneralSecurityException {
        return encrypt(plaintext, password, DEFAULT_ITERATIONS, DEFAULT_SALT_BYTES);
    }

    /**
     * Encrypts with a fresh random salt of the requested length and a fresh random nonce.
     *
     * @param plaintext serialized configuration, up to 1 MiB
     * @param password nonempty caller-owned password
     * @param iterations PBKDF2 iterations
     * @param saltBytes number of random salt bytes to generate
     * @return an unpadded Base64url share
     * @throws IllegalArgumentException for invalid input or unsupported parameters
     * @throws GeneralSecurityException if the cryptographic provider fails
     */
    public static String encrypt(byte[] plaintext, char[] password, int iterations, int saltBytes)
            throws GeneralSecurityException {
        checkParameters(iterations, saltBytes);
        byte[] salt = new byte[saltBytes];
        RANDOM.nextBytes(salt);
        return encrypt(plaintext, password, iterations, salt);
    }

    /**
     * Encrypts with a caller-supplied salt and a fresh random nonce.
     *
     * @param plaintext serialized configuration, up to 1 MiB
     * @param password nonempty caller-owned password
     * @param iterations PBKDF2 iterations
     * @param salt fresh random salt, unique to this share
     * @return an unpadded Base64url share
     * @throws IllegalArgumentException for invalid input or unsupported parameters
     * @throws GeneralSecurityException if the cryptographic provider fails
     */
    public static String encrypt(byte[] plaintext, char[] password, int iterations, byte[] salt)
            throws GeneralSecurityException {
        checkPassword(password);
        checkParameters(iterations, salt == null ? 0 : salt.length);
        if (plaintext == null || plaintext.length > MAX_PLAINTEXT_BYTES) {
            throw new IllegalArgumentException("Invalid plaintext length");
        }

        byte[] nonce = new byte[NONCE_BYTES];
        RANDOM.nextBytes(nonce);
        byte[] frame = new byte[OVERHEAD + salt.length + plaintext.length];
        int headerSize = ByteBuffer.wrap(frame)
                .put(VERSION).putInt(iterations).put((byte) salt.length).put(salt).put(nonce)
                .position();

        Cipher cipher = initCipher(Cipher.ENCRYPT_MODE, password, iterations, frame, headerSize);
        cipher.doFinal(plaintext, 0, plaintext.length, frame, headerSize);
        return ENCODER.encodeToString(frame);
    }

    /**
     * Verifies the whole share before returning any plaintext.
     *
     * @param encoded an unpadded Base64url share
     * @param password nonempty caller-owned password
     * @return authenticated configuration bytes
     * @throws IllegalArgumentException for malformed input or unsupported parameters
     * @throws AEADBadTagException for an incorrect password or failed authentication
     * @throws GeneralSecurityException if the cryptographic provider fails
     */
    public static byte[] decrypt(String encoded, char[] password) throws GeneralSecurityException {
        checkPassword(password);
        byte[] frame = decode(encoded);
        ByteBuffer header = ByteBuffer.wrap(frame);
        if (header.get() != VERSION) {
            throw new IllegalArgumentException("Unsupported share version");
        }
        int iterations = header.getInt();
        int saltBytes = Byte.toUnsignedInt(header.get());
        checkParameters(iterations, saltBytes);
        int plaintextBytes = frame.length - OVERHEAD - saltBytes;
        if (plaintextBytes < 0 || plaintextBytes > MAX_PLAINTEXT_BYTES) {
            throw new IllegalArgumentException("Invalid share length");
        }

        int headerSize = PREFIX_BYTES + saltBytes + NONCE_BYTES;
        Cipher cipher = initCipher(Cipher.DECRYPT_MODE, password, iterations, frame, headerSize);
        try {
            return cipher.doFinal(frame, headerSize, frame.length - headerSize);
        } catch (BadPaddingException e) {
            throw new AEADBadTagException("Share authentication failed");
        }
    }

    private static byte[] decode(String encoded) {
        if (encoded == null || encoded.length() > MAX_ENCODED_CHARS) {
            throw new IllegalArgumentException("Invalid share length");
        }
        byte[] frame;
        try {
            frame = Base64.getUrlDecoder().decode(encoded);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid share encoding");
        }
        // Reject padding and alternate encodings with nonzero unused bits.
        if (frame.length < OVERHEAD + MIN_SALT_BYTES || !ENCODER.encodeToString(frame).equals(encoded)) {
            throw new IllegalArgumentException("Invalid share encoding");
        }
        return frame;
    }

    private static void checkParameters(int iterations, int saltBytes) {
        if (iterations < MIN_ITERATIONS || iterations > MAX_ITERATIONS
                || saltBytes < MIN_SALT_BYTES || saltBytes > MAX_SALT_BYTES) {
            throw new IllegalArgumentException("Unsupported share parameters");
        }
    }

    private static void checkPassword(char[] password) {
        if (password == null || password.length == 0 || password.length > MAX_PASSWORD_CHARS) {
            throw new IllegalArgumentException("Invalid password length");
        }
        // Do not allow lossy conversion of isolated UTF-16 surrogates by the provider.
        for (int i = 0; i < password.length; i++) {
            if (!Character.isSurrogate(password[i])) {
                continue;
            }
            if (i + 1 == password.length || !Character.isSurrogatePair(password[i], password[i + 1])) {
                throw new IllegalArgumentException("Invalid password encoding");
            }
            i++;
        }
    }

    private static Cipher initCipher(int mode, char[] password, int iterations, byte[] frame, int headerSize)
            throws GeneralSecurityException {
        int nonceOffset = headerSize - NONCE_BYTES;
        byte[] salt = Arrays.copyOfRange(frame, PREFIX_BYTES, nonceOffset);
        PBEKeySpec spec = new PBEKeySpec(password, salt, iterations, KEY_BITS);
        byte[] key = null;
        try {
            key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(mode, new SecretKeySpec(key, "AES"),
                    new GCMParameterSpec(TAG_BYTES * 8, frame, nonceOffset, NONCE_BYTES));
            cipher.updateAAD(frame, 0, headerSize);
            return cipher;
        } finally {
            spec.clearPassword();
            if (key != null) {
                Arrays.fill(key, (byte) 0);
            }
        }
    }
}
