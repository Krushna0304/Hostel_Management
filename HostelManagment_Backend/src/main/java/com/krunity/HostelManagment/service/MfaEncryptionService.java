package com.krunity.HostelManagment.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * AES-256-GCM encryption service for MFA TOTP secrets.
 * Uses Galois/Counter Mode for authenticated encryption.
 */
@Slf4j
@Service
public class MfaEncryptionService {

    private static final String ALGORITHM = "AES/GCM/NoPadding";
    private static final int GCM_IV_LENGTH = 12; // 96 bits
    private static final int GCM_TAG_LENGTH = 128; // 128 bits

    @Value("${spring.profiles.active:dev}")
    private String activeProfile;

    private final SecretKey secretKey;
    private final SecureRandom secureRandom;
    private final String configuredKey;

    public MfaEncryptionService(@Value("${app.mfa.totp.encryption-key:}") String encryptionKey) {
        this.secureRandom = new SecureRandom(); // Initialize first
        this.configuredKey = encryptionKey;
        
        if (encryptionKey == null || encryptionKey.isEmpty()) {
            log.warn("⚠️ No MFA encryption key configured. Using generated key. Set app.mfa.totp.encryption-key in production!");
            encryptionKey = generateRandomKey();
        }
        
        // Ensure key is 32 bytes (256 bits)
        byte[] keyBytes = encryptionKey.getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < 32) {
            byte[] paddedKey = new byte[32];
            System.arraycopy(keyBytes, 0, paddedKey, 0, Math.min(keyBytes.length, 32));
            keyBytes = paddedKey;
        } else if (keyBytes.length > 32) {
            byte[] truncatedKey = new byte[32];
            System.arraycopy(keyBytes, 0, truncatedKey, 0, 32);
            keyBytes = truncatedKey;
        }
        
        this.secretKey = new SecretKeySpec(keyBytes, "AES");
        
        log.info("✅ MfaEncryptionService initialized with AES-256-GCM");
    }

    @PostConstruct
    public void init() {
        // Validate encryption key in production
        if ("prod".equals(activeProfile)) {
            if (configuredKey == null || configuredKey.isBlank()) {
                throw new IllegalStateException("MFA_TOTP_ENCRYPTION_KEY must be configured in production");
            }
        } else {
            if (configuredKey == null || configuredKey.isBlank()) {
                log.warn("⚠️ MFA encryption key not configured in {} environment. This is acceptable for non-production.", activeProfile);
            }
        }
    }

    /**
     * Encrypt plaintext using AES-256-GCM
     * Returns Base64-encoded string: IV + ciphertext + auth tag
     */
    public String encrypt(String plaintext) {
        try {
            byte[] iv = new byte[GCM_IV_LENGTH];
            secureRandom.nextBytes(iv);

            Cipher cipher = Cipher.getInstance(ALGORITHM);
            GCMParameterSpec parameterSpec = new GCMParameterSpec(GCM_TAG_LENGTH, iv);
            cipher.init(Cipher.ENCRYPT_MODE, secretKey, parameterSpec);

            byte[] ciphertext = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));

            ByteBuffer byteBuffer = ByteBuffer.allocate(iv.length + ciphertext.length);
            byteBuffer.put(iv);
            byteBuffer.put(ciphertext);

            return Base64.getEncoder().encodeToString(byteBuffer.array());
        } catch (Exception e) {
            log.error("MFA encryption failed", e);
            throw new RuntimeException("Failed to encrypt MFA secret", e);
        }
    }

    /**
     * Decrypt Base64-encoded ciphertext
     */
    public String decrypt(String encryptedBase64) {
        try {
            byte[] decoded = Base64.getDecoder().decode(encryptedBase64);

            ByteBuffer byteBuffer = ByteBuffer.wrap(decoded);
            byte[] iv = new byte[GCM_IV_LENGTH];
            byteBuffer.get(iv);
            byte[] ciphertext = new byte[byteBuffer.remaining()];
            byteBuffer.get(ciphertext);

            Cipher cipher = Cipher.getInstance(ALGORITHM);
            GCMParameterSpec parameterSpec = new GCMParameterSpec(GCM_TAG_LENGTH, iv);
            cipher.init(Cipher.DECRYPT_MODE, secretKey, parameterSpec);

            byte[] plaintext = cipher.doFinal(ciphertext);
            return new String(plaintext, StandardCharsets.UTF_8);
        } catch (Exception e) {
            log.error("MFA decryption failed", e);
            throw new RuntimeException("Failed to decrypt MFA secret", e);
        }
    }

    private String generateRandomKey() {
        byte[] key = new byte[32];
        secureRandom.nextBytes(key);
        return Base64.getEncoder().encodeToString(key);
    }
}
