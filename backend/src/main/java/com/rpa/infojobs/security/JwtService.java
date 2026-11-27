package com.rpa.infojobs.security;

import com.rpa.infojobs.config.JwtProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Map;
import java.util.UUID;

/**
 * Emissão e validação de JWT (HS256/HS384/HS512 conforme o tamanho da chave).
 *
 * A chave é obrigatória e validada no boot: é melhor a aplicação não subir
 * do que subir assinando tokens com uma chave conhecida.
 */
@Service
public class JwtService {

    private static final int MIN_KEY_BYTES = 32;
    private static final long CLOCK_SKEW_SECONDS = 30;

    private final SecretKey signingKey;
    private final Duration expiration;
    private final String issuer;

    public JwtService(JwtProperties properties) {
        this.expiration = properties.getExpiration() == null ? Duration.ofHours(8) : properties.getExpiration();
        this.issuer = properties.getIssuer();

        String configuredSecret = properties.getSecret();
        if (configuredSecret == null || configuredSecret.isBlank()) {
            throw new IllegalStateException(
                    "JWT_SECRET não configurado. Gere um valor com 'openssl rand -base64 48' e exponha como variável de ambiente.");
        }

        byte[] keyBytes;
        try {
            keyBytes = Decoders.BASE64.decode(configuredSecret);
        } catch (RuntimeException ex) {
            throw new IllegalStateException("JWT_SECRET deve estar em Base64. Gere com 'openssl rand -base64 48'.", ex);
        }

        if (keyBytes.length < MIN_KEY_BYTES) {
            throw new IllegalStateException(
                    "JWT_SECRET decodifica para %d bytes; o mínimo para HMAC-SHA256 é %d. Gere com 'openssl rand -base64 48'."
                            .formatted(keyBytes.length, MIN_KEY_BYTES));
        }

        this.signingKey = Keys.hmacShaKeyFor(keyBytes);
    }

    public String generateToken(UserDetails userDetails) {
        Instant now = Instant.now();
        String role = userDetails.getAuthorities().stream()
                .findFirst()
                .map(authority -> authority.getAuthority())
                .orElse("");

        return Jwts.builder()
                .issuer(issuer)
                .id(UUID.randomUUID().toString())
                .subject(userDetails.getUsername())
                .claims(Map.of("role", role))
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(expiration)))
                .signWith(signingKey)
                .compact();
    }

    public String extractUsername(String token) {
        return parseClaims(token).getSubject();
    }

    public Instant extractExpiration(String token) {
        return parseClaims(token).getExpiration().toInstant();
    }

    public boolean isTokenValid(String token, UserDetails userDetails) {
        try {
            Claims claims = parseClaims(token);
            String subject = claims.getSubject();
            Date expirationDate = claims.getExpiration();
            return subject != null
                    && subject.equalsIgnoreCase(userDetails.getUsername())
                    && expirationDate != null
                    && expirationDate.toInstant().isAfter(Instant.now());
        } catch (JwtException | IllegalArgumentException ex) {
            return false;
        }
    }

    public long getExpirationMillis() {
        return expiration.toMillis();
    }

    public String getIssuer() {
        return issuer;
    }

    private Claims parseClaims(String token) {
        return Jwts.parser()
                .requireIssuer(issuer)
                .clockSkewSeconds(CLOCK_SKEW_SECONDS)
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}
