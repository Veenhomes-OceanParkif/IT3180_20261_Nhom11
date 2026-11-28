package com.bluemoon.aas.security;

import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Date;

/**
 * JWT Token Provider – NFR-SEC-002, OQ-13
 * Stateless REST API, HS512 algorithm
 */
@Component
@Slf4j
public class JwtTokenProvider {

    private final SecretKey secretKey;
    private final long expirationMs;

    public JwtTokenProvider(
            @Value("${app.jwt.secret}") String secret,
            @Value("${app.jwt.expiration-ms}") long expirationMs) {
        try {
            // SHA-512 băm secret thành đúng 64 bytes (512 bits) chuẩn cho HS512
            MessageDigest md = MessageDigest.getInstance("SHA-512");
            byte[] keyBytes = md.digest(secret.getBytes(StandardCharsets.UTF_8));
            this.secretKey = Keys.hmacShaKeyFor(keyBytes);
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-512 không khả dụng", e);
        }
        this.expirationMs = expirationMs;
    }

    /**
     * Phát hành JWT với các claims theo spec
     */
    public String generateToken(Long uid, String username, String role, boolean mustChangePassword) {
        Date now = new Date();
        Date expiry = new Date(now.getTime() + expirationMs);

        return Jwts.builder()
                .subject(username)                              // sub
                .claim("uid", uid)                             // uid
                .claim("role", role)                          // role
                .claim("mustChangePassword", mustChangePassword) // mustChangePassword
                .issuedAt(now)                                 // iat
                .expiration(expiry)                            // exp
                .signWith(secretKey, Jwts.SIG.HS512)
                .compact();
    }

    /**
     * Lấy Claims từ token (đã xác thực chữ ký)
     */
    public Claims parseToken(String token) {
        return Jwts.parser()
                .verifyWith(secretKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    /**
     * Kiểm tra token hợp lệ
     */
    public boolean validateToken(String token) {
        try {
            parseToken(token);
            return true;
        } catch (ExpiredJwtException e) {
            log.debug("[JWT] Token hết hạn");
        } catch (UnsupportedJwtException e) {
            log.debug("[JWT] Token không được hỗ trợ");
        } catch (MalformedJwtException e) {
            log.debug("[JWT] Token không đúng định dạng");
        } catch (Exception e) {
            log.debug("[JWT] Token không hợp lệ: {}", e.getMessage());
        }
        return false;
    }

    public long getExpirationMs() {
        return expirationMs;
    }
}
