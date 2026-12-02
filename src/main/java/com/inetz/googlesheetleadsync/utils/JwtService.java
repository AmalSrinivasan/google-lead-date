
package com.inetz.googlesheetleadsync.utils;

import java.util.Date;
import javax.crypto.SecretKey;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.inetz.googlesheetleadsync.entity.User;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;

@Service
public class JwtService {

    private final SecretKey key;
    private final long accessExpiry;
    private final long refreshExpiry;

    public JwtService(
            @Value("${jwt.secret}") String secret,
            @Value("${jwt.expiration}") long accessExpiry,
            @Value("${jwt.refresh-expiration}") long refreshExpiry) {

        byte[] bytes = Decoders.BASE64.decode(secret);

        if (bytes.length < 32) {
            throw new IllegalArgumentException(
                "JWT secret must decode to at least 32 bytes"
            );
        }

        this.key = Keys.hmacShaKeyFor(bytes);
        this.accessExpiry = accessExpiry;
        this.refreshExpiry = refreshExpiry;
    }

    private String create(
            User user, String type, long expiry) {

        long now = System.currentTimeMillis();

        return Jwts.builder()
            .issuer("inetz-lms")
            .subject(user.getEmail())
            .claim("type", type)
            .claim("tv", user.getTokenVersion())
            .issuedAt(new Date(now))
            .expiration(new Date(now + expiry))
            .signWith(key, Jwts.SIG.HS256)
            .compact();
    }

    public String generateAccessToken(User user) {
        return create(user, "access", accessExpiry);
    }

    public String generateRefreshToken(User user) {
        return create(user, "refresh", refreshExpiry);
    }

    public Claims parse(String token) {

        Claims claims = Jwts.parser()
            .verifyWith(key)
            .build()
            .parseSignedClaims(token)
            .getPayload();

        if (!"inetz-lms".equals(claims.getIssuer())) {
            throw new IllegalArgumentException("Invalid issuer");
        }

        return claims;
    }

    public boolean validate(
            String token, User user, String expectedType) {

        try {
            Claims claims = parse(token);
            Integer version = claims.get("tv", Integer.class);

            return user.isActive()
                && claims.getSubject().equalsIgnoreCase(
                    user.getEmail()
                )
                && expectedType.equals(
                    claims.get("type", String.class)
                )
                && version != null
                && version.intValue() == user.getTokenVersion();
        } catch (Exception ex) {
            return false;
        }
    }

    public String extractEmail(String token) {
        return parse(token).getSubject();
    }
}
