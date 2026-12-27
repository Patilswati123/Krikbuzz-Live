package com.krikbuzz.security;

import com.krikbuzz.entity.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Date;

@Service
public class JwtService {

    private static final Logger log = LoggerFactory.getLogger(JwtService.class);

    private final SecretKey signingKey;
    private final long expirationMs;

    public JwtService(
            @Value("${app.jwt.secret:}") String configuredSecret,
            @Value("${app.jwt.expiration-ms:86400000}") long expirationMs
    ) {
        this.expirationMs = expirationMs;
        this.signingKey = buildKey(configuredSecret);
    }

    private SecretKey buildKey(String configuredSecret) {
        try {
            if (configuredSecret == null || configuredSecret.isBlank()) {
                byte[] randomBytes = new byte[48];
                new SecureRandom().nextBytes(randomBytes);
                log.warn("JWT_SECRET environment variable is not set; using an ephemeral random secret for this process. Set JWT_SECRET in production!");
                return Keys.hmacShaKeyFor(randomBytes);
            }
            byte[] keyBytes = configuredSecret.trim().getBytes(StandardCharsets.UTF_8);
            if (keyBytes.length < 32) {
                log.warn("JWT_SECRET is shorter than 32 bytes; deriving a 256-bit key via SHA-256. Use a >= 32 byte secret in production.");
                keyBytes = MessageDigest.getInstance("SHA-256").digest(keyBytes);
            }
            return Keys.hmacShaKeyFor(keyBytes);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to initialize JWT signing key", ex);
        }
    }

    public String generateToken(User user) {
        Instant now = Instant.now();
        Instant exp = now.plusMillis(expirationMs);
        return Jwts.builder()
                .subject(user.getEmail())
                .claim("uid", user.getId())
                .claim("role", user.getRole().name())
                .claim("name", user.getName())
                .issuedAt(Date.from(now))
                .expiration(Date.from(exp))
                .signWith(signingKey)
                .compact();
    }

    public Claims extractAllClaims(String token) {
        return Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public String extractEmail(String token) {
        return extractAllClaims(token).getSubject();
    }

    public boolean isTokenValid(String token) {
        try {
            Claims claims = extractAllClaims(token);
            Date exp = claims.getExpiration();
            return exp != null && exp.after(new Date());
        } catch (Exception ex) {
            return false;
        }
    }
}
