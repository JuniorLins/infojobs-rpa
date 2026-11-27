package com.rpa.infojobs.security;

import com.rpa.infojobs.config.CryptoProperties;
import com.rpa.infojobs.exception.CredentialEncryptionException;
import org.junit.jupiter.api.Test;

import javax.crypto.Cipher;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AesEncryptionServiceTest {

    private static final String KEY = "0123456789abcdef0123456789abcdef";

    private AesEncryptionService newService(String key) {
        CryptoProperties properties = new CryptoProperties();
        properties.setKey(key);
        return new AesEncryptionService(properties);
    }

    @Test
    void criptografaEDescriptografaIdaEVolta() {
        AesEncryptionService service = newService(KEY);

        String cifrado = service.encrypt("senha-super-secreta");

        assertThat(cifrado).startsWith("v1:");
        assertThat(service.decrypt(cifrado)).isEqualTo("senha-super-secreta");
    }

    @Test
    void usaIvAleatorioEmCadaCriptografia() {
        AesEncryptionService service = newService(KEY);

        String primeiro = service.encrypt("mesma-senha");
        String segundo = service.encrypt("mesma-senha");

        assertThat(primeiro).isNotEqualTo(segundo);
        assertThat(service.decrypt(primeiro)).isEqualTo("mesma-senha");
        assertThat(service.decrypt(segundo)).isEqualTo("mesma-senha");
    }

    @Test
    void leCredencialNoFormatoLegadoEcb() throws Exception {
        AesEncryptionService service = newService(KEY);

        // Simula um valor gravado pelo código antigo (AES/ECB/PKCS5Padding)
        Cipher legacy = Cipher.getInstance("AES/ECB/PKCS5Padding");
        legacy.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(KEY.getBytes(StandardCharsets.UTF_8), "AES"));
        String valorLegado = Base64.getEncoder()
                .encodeToString(legacy.doFinal("senha-antiga".getBytes(StandardCharsets.UTF_8)));

        assertThat(service.isLegacy(valorLegado)).isTrue();
        assertThat(service.decrypt(valorLegado)).isEqualTo("senha-antiga");
    }

    @Test
    void detectaAdulteracaoNoTextoCifrado() {
        AesEncryptionService service = newService(KEY);
        String cifrado = service.encrypt("senha");

        char ultimo = cifrado.charAt(cifrado.length() - 1);
        String adulterado = cifrado.substring(0, cifrado.length() - 1) + (ultimo == 'A' ? 'B' : 'A');

        assertThatThrownBy(() -> service.decrypt(adulterado))
                .isInstanceOf(CredentialEncryptionException.class);
    }

    @Test
    void recusaChaveComTamanhoInvalido() {
        assertThatThrownBy(() -> newService("chave-curta"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("INFOJOBS_AES_KEY");
    }

    @Test
    void recusaChaveAusente() {
        assertThatThrownBy(() -> newService(" "))
                .isInstanceOf(IllegalStateException.class);
    }
}
