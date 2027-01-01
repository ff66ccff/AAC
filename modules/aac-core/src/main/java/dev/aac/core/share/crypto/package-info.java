/**
 * Offline configuration sharing using only the JDK. Both endpoints need
 * PBKDF2WithHmacSHA256 and AES-256-GCM support. Exchange a strong, unique
 * password separately from the share. Treat the share as untrusted input.
 *
 * <pre>{@code
 * // configBytes are the serialized configuration (UTF-8 for text).
 * // password is a caller-owned char[] supplied at runtime.
 * try {
 *     String share = ShareCrypto.encrypt(configBytes, password);
 *     byte[] restored = ShareCrypto.decrypt(share, password);
 * } finally {
 *     java.util.Arrays.fill(password, '\0');
 * }
 * }</pre>
 *
 * <p>Passwords must be well-formed UTF-16 (1 to 1024 code units), used
 * without normalization. Payloads range from zero bytes to 1 MiB. The default
 * is 600,000 iterations and a fresh 16-byte random salt. The overloads accept
 * 600,000 to 2,000,000 iterations and either a salt size or a fresh random
 * salt of 16 to 64 bytes. Each encryption generates a new 12-byte nonce.
 *
 * <p>Version 1 uses unpadded Base64url. The binary header contains version
 * (one byte, 1), PBKDF2 iteration count (four bytes, big-endian), salt length
 * (one byte), salt, and nonce. PBKDF2-HMAC-SHA256 derives a 256-bit AES key.
 * GCM authenticates the complete header as additional authenticated data.
 * Ciphertext and the 16-byte authentication tag follow the header.
 *
 * <p>Invalid arguments, malformed encoding and unsupported parameters cause
 * {@link java.lang.IllegalArgumentException}. Treat
 * {@link javax.crypto.AEADBadTagException} as a single authentication failure
 * for an incorrect password or an altered share. Only parse and validate the
 * configuration after successful decryption. Other
 * {@link java.security.GeneralSecurityException} failures indicate a provider issue.
 */
package dev.aac.core.share.crypto;
