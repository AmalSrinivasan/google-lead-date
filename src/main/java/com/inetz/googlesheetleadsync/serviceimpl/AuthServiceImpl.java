
package com.inetz.googlesheetleadsync.serviceimpl;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.inetz.googlesheetleadsync.entity.RefreshSession;
import com.inetz.googlesheetleadsync.entity.User;
import com.inetz.googlesheetleadsync.repository.UserRepository;
import com.inetz.googlesheetleadsync.repository.RefreshSessionRepository;
import com.inetz.googlesheetleadsync.service.AuthService;
import com.inetz.googlesheetleadsync.utils.JwtService;

@Service
public class AuthServiceImpl implements AuthService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwt;
    private final long accessExpiry;
    private final long refreshExpiry;
    private final RefreshSessionRepository sessions;
    private final SecureRandom random = new SecureRandom();

    public AuthServiceImpl(
            UserRepository users,
            PasswordEncoder passwordEncoder,
            JwtService jwt,
            RefreshSessionRepository sessions,
            @Value("${jwt.expiration}") long accessExpiry,
            @Value("${jwt.refresh-expiration}") long refreshExpiry) {

        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.jwt = jwt;
        this.accessExpiry = accessExpiry;
        this.refreshExpiry = refreshExpiry;
        this.sessions = sessions;
    }

    private ResponseStatusException unauthorized() {
        return new ResponseStatusException(
            HttpStatus.UNAUTHORIZED,
            "Invalid email, password or token"
        );
    }

    private Tokens issueTokens(User user) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String refreshToken = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        sessions.save(new RefreshSession(hash(refreshToken), user.getId(), user.getTokenVersion(),
            Instant.now().plusMillis(refreshExpiry)));
        return new Tokens(
            "Bearer",
            jwt.generateAccessToken(user),
            refreshToken,
            accessExpiry / 1000
        );
    }

    @Override
    @Transactional
    public Tokens login(String email, String password) {

        if (email == null || password == null) {
            throw unauthorized();
        }

        User user = users.findByEmailIgnoreCase(
            email.trim().toLowerCase(Locale.ROOT)
        ).orElseThrow(this::unauthorized);

        if (!user.isActive() ||
            !passwordEncoder.matches(
                password, user.getPassword()
            )) {
            throw unauthorized();
        }

        return issueTokens(user);
    }

    @Override
    @Transactional
    public Tokens refresh(String refreshToken) {

        if (!validFormat(refreshToken)) {
            throw unauthorized();
        }

        RefreshSession session = sessions.lockByTokenHash(hash(refreshToken))
            .orElseThrow(this::unauthorized);
        if (!session.getExpiresAt().isAfter(Instant.now())) {
            throw unauthorized();
        }

        User user = users.findById(session.getUserId())
            .orElseThrow(this::unauthorized);

        if (!user.isActive() || user.getTokenVersion() != session.getTokenVersion()) {
            throw unauthorized();
        }

        sessions.delete(session);
        return issueTokens(user);
    }

    @Override
    @Transactional
    public void logout(String refreshToken) {
        if (validFormat(refreshToken)) {
            sessions.lockByTokenHash(hash(refreshToken)).ifPresent(sessions::delete);
        }
    }

    private boolean validFormat(String token) {
        return token != null && token.matches("[A-Za-z0-9_-]{43}");
    }

    private String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.US_ASCII));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }
}
