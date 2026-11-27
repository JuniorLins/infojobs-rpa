package com.rpa.infojobs.security;

import com.rpa.infojobs.config.CryptoProperties;
import com.rpa.infojobs.exception.CredentialEncryptionException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Set;

/**
 * Criptografia das senhas do InfoJobs (precisam ser reversíveis para o
 * Selenium fazer login).
 *
 * Formato atual: "v1:" + Base64(IV[12] || ciphertext+tag)  → AES-256-GCM.
 * O GCM é autenticado: alterar o texto cifrado invalida a decifragem.
 *
 * Compatibilidade: valores gravados pelo código antigo (AES/ECB sem IV,
 * sem prefixo) continuam legíveis via {@link #decrypt(String)}, mas são
 * marcados como legados por {@link #isLegacy(String)} para que possam ser
 * regravados no formato novo.
 */
@Service
public class AesEncryptionService {

    private static final Logger log = LoggerFactory.getLogger(AesEncryptionService.class);

    private static final String PREFIX = "v1:";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final String LEGACY_TRANSFORMATION = "AES/ECB/PKCS5Padding";
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;
    private static final Set<Integer> VALID_KEY_LENGTHS = Set.of(16, 24, 32);

    private final SecretKeySpec keySpec;
    private final SecureRandom secureRandom = new SecureRandom();

    public AesEncryptionService(CryptoProperties properties) {
        String configuredKey = properties.getKey();
        if (configuredKey == null || configuredKey.isBlank()) {
            throw new IllegalStateException(
                    "INFOJOBS_AES_KEY não configurada. Gere com 'openssl rand -hex 16' (32 caracteres).");
        }

        byte[] keyBytes = configuredKey.getBytes(StandardCharsets.UTF_8);
        if (!VALID_KEY_LENGTHS.contains(keyBytes.length)) {
            throw new IllegalStateException(
                    "INFOJOBS_AES_KEY deve ter 16, 24 ou 32 bytes; recebido %d. Gere com 'openssl rand -hex 16'."
                            .formatted(keyBytes.length));
        }

        this.keySpec = new SecretKeySpec(keyBytes, "AES");
    }

    public String encrypt(String plainText) {
        if (plainText == null) {
            throw new IllegalArgumentException("Texto para criptografar não pode ser nulo");
        }
        try {
            byte[] iv = new byte[IV_BYTES];
            secureRandom.nextBytes(iv);

            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, keySpec, new GCMParameterSpec(TAG_BITS, iv));
            byte[] cipherText = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));

            byte[] payload = ByteBuffer.allocate(iv.length + cipherText.length)
                    .put(iv)
                    .put(cipherText)
                    .array();

            return PREFIX + Base64.getEncoder().encodeToString(payload);
        } catch (Exception ex) {
            throw new CredentialEncryptionException("Falha ao criptografar credencial", ex);
        }
    }

    public String decrypt(String storedValue) {
        if (storedValue == null || storedValue.isBlank()) {
            throw new CredentialEncryptionException("Credencial criptografada vazia");
        }
        return storedValue.startsWith(PREFIX) ? decryptGcm(storedValue) : decryptLegacyEcb(storedValue);
    }

    /** Indica se o valor ainda está no formato antigo (ECB) e deve ser regravado. */
    public boolean isLegacy(String storedValue) {
        return storedValue != null && !storedValue.startsWith(PREFIX);
    }

    private String decryptGcm(String storedValue) {
        try {
            byte[] payload = Base64.getDecoder().decode(storedValue.substring(PREFIX.length()));
            if (payload.length <= IV_BYTES) {
                throw new CredentialEncryptionException("Payload criptografado inválido");
            }

            byte[] iv = new byte[IV_BYTES];
            byte[] cipherText = new byte[payload.length - IV_BYTES];
            System.arraycopy(payload, 0, iv, 0, IV_BYTES);
            System.arraycopy(payload, IV_BYTES, cipherText, 0, cipherText.length);

            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, keySpec, new GCMParameterSpec(TAG_BITS, iv));
            return new String(cipher.doFinal(cipherText), StandardCharsets.UTF_8);
        } catch (CredentialEncryptionException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new CredentialEncryptionException("Falha ao descriptografar credencial (GCM)", ex);
        }
    }

    @SuppressWarnings("java:S5542") // leitura de dados legados: necessário para migração
    private String decryptLegacyEcb(String storedValue) {
        try {
            Cipher cipher = Cipher.getInstance(LEGACY_TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, keySpec);
            byte[] decrypted = cipher.doFinal(Base64.getDecoder().decode(storedValue));
            log.warn("Credencial em formato legado (AES/ECB) foi descriptografada; regrave no formato v1 (GCM).");
            return new String(decrypted, StandardCharsets.UTF_8);
        } catch (Exception ex) {
            throw new CredentialEncryptionException("Falha ao descriptografar credencial (formato legado)", ex);
        }
    }
}
