package com.docuflow.security;

import com.docuflow.pojo.converter.EncryptedStringConverter;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AesGcmEncryptorTest {

    @Test
    void encryptAndDecrypt_ShouldRoundTripUtf8Text() {
        AesGcmEncryptor encryptor = new AesGcmEncryptor("test-secret-key-2026");
        String original = "Hồ sơ ứng viên Java Spring Boot & Tiếng Việt có dấu!";

        String encrypted = encryptor.encrypt(original);

        assertNotNull(encrypted);
        assertTrue(encrypted.startsWith("enc:v1:"));
        assertNotEquals(original, encrypted);
        assertEquals(original, encryptor.decrypt(encrypted));
    }

    @Test
    void encrypt_SamePlaintextTwice_ShouldProduceDifferentCiphertextsDueToRandomIv() {
        AesGcmEncryptor encryptor = new AesGcmEncryptor("test-secret-key-2026");
        String original = "Confidential contract text";

        String first = encryptor.encrypt(original);
        String second = encryptor.encrypt(original);

        assertNotEquals(first, second);
        assertEquals(original, encryptor.decrypt(first));
        assertEquals(original, encryptor.decrypt(second));
    }

    @Test
    void encryptAndDecrypt_NullAndLegacyPlaintextAndAlreadyEncrypted_ShouldBeHandledSafely() {
        AesGcmEncryptor encryptor = new AesGcmEncryptor("test-secret-key-2026");

        assertNull(encryptor.encrypt(null));
        assertNull(encryptor.decrypt(null));

        // Legacy unencrypted row in DB
        assertEquals("legacy plain text", encryptor.decrypt("legacy plain text"));

        // Already encrypted value should not be double-encrypted
        String once = encryptor.encrypt("sensitive");
        assertEquals(once, encryptor.encrypt(once));
    }

    @Test
    void decrypt_WithWrongKeyOrTamperedCiphertext_ShouldThrowIllegalStateException() {
        AesGcmEncryptor encryptorA = new AesGcmEncryptor("key-A");
        AesGcmEncryptor encryptorB = new AesGcmEncryptor("key-B");

        String encrypted = encryptorA.encrypt("secret document");

        assertThrows(IllegalStateException.class, () -> encryptorB.decrypt(encrypted));
        assertThrows(IllegalStateException.class, () -> encryptorA.decrypt(encrypted + "tampered"));
        assertThrows(IllegalStateException.class, () -> encryptorA.decrypt("enc:v1:c2hvcnQ="));
    }

    @Test
    void constructor_BlankSecretKey_ShouldThrowIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class, () -> new AesGcmEncryptor(""));
        assertThrows(IllegalArgumentException.class, () -> new AesGcmEncryptor("   "));
        assertThrows(IllegalArgumentException.class, () -> new AesGcmEncryptor(null));
    }

    @Test
    void converter_ShouldEncryptAndDecryptTransparently() {
        AesGcmEncryptor encryptor = new AesGcmEncryptor("converter-key");
        EncryptedStringConverter converter = new EncryptedStringConverter(encryptor);

        String dbValue = converter.convertToDatabaseColumn("Sensitive CV content");
        assertTrue(dbValue.startsWith("enc:v1:"));
        assertEquals("Sensitive CV content", converter.convertToEntityAttribute(dbValue));
        assertNull(converter.convertToDatabaseColumn(null));
        assertNull(converter.convertToEntityAttribute(null));
    }
}
