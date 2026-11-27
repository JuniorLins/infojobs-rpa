package com.rpa.infojobs.security;

import com.rpa.infojobs.config.JwtProperties;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;

import java.time.Duration;
import java.util.Base64;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static final String VALID_SECRET = Base64.getEncoder().encodeToString(new byte[48]);

    private JwtProperties properties(String secret, Duration expiration) {
        JwtProperties properties = new JwtProperties();
        properties.setSecret(secret);
        properties.setExpiration(expiration);
        properties.setIssuer("infojobs-rpa");
        return properties;
    }

    private UserDetails user() {
        return new User("fulano@exemplo.com", "irrelevante",
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
    }

    @Test
    void geraTokenValidoComSubjectDoUsuario() {
        JwtService service = new JwtService(properties(VALID_SECRET, Duration.ofHours(1)));

        String token = service.generateToken(user());

        assertThat(token).isNotBlank();
        assertThat(service.extractUsername(token)).isEqualTo("fulano@exemplo.com");
        assertThat(service.isTokenValid(token, user())).isTrue();
    }

    @Test
    void rejeitaTokenExpirado() {
        // Token já expirado (bem além do clock skew de 30s)
        JwtService service = new JwtService(properties(VALID_SECRET, Duration.ofMinutes(-10)));
        String token = service.generateToken(user());

        assertThat(service.isTokenValid(token, user())).isFalse();
    }

    @Test
    void rejeitaTokenDeOutroUsuario() {
        JwtService service = new JwtService(properties(VALID_SECRET, Duration.ofHours(1)));
        String token = service.generateToken(user());

        UserDetails outro = new User("outro@exemplo.com", "x",
                List.of(new SimpleGrantedAuthority("ROLE_CANDIDATE")));

        assertThat(service.isTokenValid(token, outro)).isFalse();
    }

    @Test
    void rejeitaSegredoAusente() {
        assertThatThrownBy(() -> new JwtService(properties("", Duration.ofHours(1))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT_SECRET");
    }

    @Test
    void rejeitaSegredoCurto() {
        String curto = Base64.getEncoder().encodeToString(new byte[16]);

        assertThatThrownBy(() -> new JwtService(properties(curto, Duration.ofHours(1))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("bytes");
    }

    @Test
    void rejeitaSegredoQueNaoEhBase64() {
        assertThatThrownBy(() -> new JwtService(properties("###nao-e-base64###", Duration.ofHours(1))))
                .isInstanceOf(IllegalStateException.class);
    }
}
