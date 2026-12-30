
package com.nexora.backend.auth;

import java.nio.charset.StandardCharsets;
import java.util.Date;

import javax.crypto.SecretKey;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

import jakarta.annotation.PostConstruct;

@Service
public class JwtService {

    @Value("${jwt.secret}")
    private String secret;

    @Value("${jwt.expiration}")
    private long expiration;

    private SecretKey signingKey;

    @PostConstruct
    public void initialize() {

        if (secret == null || secret.isBlank()) {

            throw new IllegalStateException(
                    "JWT secret must be configured");
        }

        byte[] keyBytes =
                secret.getBytes(StandardCharsets.UTF_8);

        if (keyBytes.length < 32) {

            throw new IllegalStateException(
                    "JWT secret must contain at least 32 bytes for HS256");
        }

        if (expiration <= 0) {

            throw new IllegalStateException(
                    "JWT expiration must be greater than zero");
        }

        this.signingKey = Keys.hmacShaKeyFor(keyBytes);
    }

    // =========================================================
    // GENERATE VERSION-AWARE JWT
    // =========================================================

    public String generateToken(
            Long userId,
            String email,
            String role,
            Long tokenVersion) {

        if (userId == null || userId <= 0) {

            throw new IllegalArgumentException(
                    "A valid user ID is required");
        }

        if (email == null || email.isBlank()) {

            throw new IllegalArgumentException(
                    "User email is required");
        }

        if (role == null || role.isBlank()) {

            throw new IllegalArgumentException(
                    "User role is required");
        }

        if (tokenVersion == null || tokenVersion < 0) {

            throw new IllegalArgumentException(
                    "A valid token version is required");
        }

        Date now = new Date();

        Date expiryDate =
                new Date(now.getTime() + expiration);

        return Jwts.builder()

                .subject(email)

                .claim("userId", userId)

                .claim("role", role)

                .claim("tokenVersion", tokenVersion)

                .issuedAt(now)

                .expiration(expiryDate)

                .signWith(signingKey)

                .compact();
    }

    // =========================================================
    // VALIDATE TOKEN AND EXTRACT CLAIMS
    // =========================================================

    public Claims parseClaims(String token) {

        if (token == null || token.isBlank()) {

            throw new IllegalArgumentException(
                    "JWT token is required");
        }

        Claims claims = Jwts.parser()

                .verifyWith(signingKey)

                .build()

                .parseSignedClaims(token)

                .getPayload();

        if (claims.getExpiration() == null) {

            throw new JwtException(
                    "JWT expiration is required");
        }

        return claims;
    }

    // =========================================================
    // EXTRACT EMAIL
    // =========================================================

    public String extractEmail(String token) {

        return parseClaims(token).getSubject();
    }

    // =========================================================
    // EXTRACT USER ID
    // =========================================================

    public Long extractUserId(String token) {

        return extractUserId(parseClaims(token));
    }

    public Long extractUserId(Claims claims) {

        Long userId = claims.get("userId", Long.class);

        if (userId == null || userId <= 0) {

            throw new JwtException(
                    "Invalid JWT user ID");
        }

        return userId;
    }

    // =========================================================
    // EXTRACT TOKEN VERSION
    // =========================================================

    public Long extractTokenVersion(String token) {

        return extractTokenVersion(parseClaims(token));
    }

    public Long extractTokenVersion(Claims claims) {

        Long tokenVersion =
                claims.get("tokenVersion", Long.class);

        if (tokenVersion == null || tokenVersion < 0) {

            throw new JwtException(
                    "Invalid or missing JWT token version");
        }

        return tokenVersion;
    }

    // =========================================================
    // TOKEN SIGNATURE AND EXPIRATION VALIDATION
    // =========================================================

    public boolean isTokenValid(String token) {

        try {

            parseClaims(token);

            return true;

        } catch (JwtException | IllegalArgumentException e) {

            return false;
        }
    }
}
