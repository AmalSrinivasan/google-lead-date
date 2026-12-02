
package com.inetz.googlesheetleadsync.serviceimpl;

import java.util.Locale;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.inetz.googlesheetleadsync.entity.Role;
import com.inetz.googlesheetleadsync.entity.User;
import com.inetz.googlesheetleadsync.repository.UserRepository;
import com.inetz.googlesheetleadsync.service.AuthService;
import com.inetz.googlesheetleadsync.utils.JwtService;

@Service
public class AuthServiceImpl implements AuthService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwt;
    private final long accessExpiry;

    public AuthServiceImpl(
            UserRepository users,
            PasswordEncoder passwordEncoder,
            JwtService jwt,
            @Value("${jwt.expiration}") long accessExpiry) {

        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.jwt = jwt;
        this.accessExpiry = accessExpiry;
    }

    private ResponseStatusException unauthorized() {
        return new ResponseStatusException(
            HttpStatus.UNAUTHORIZED,
            "Invalid email, password or token"
        );
    }

    private boolean enabled(User user) {

        if (!user.isActive()) {
            return false;
        }

        if (user.getRole() == Role.COUNSELLOR) {
            return user.getCounsellor() != null &&
                   user.getCounsellor().isActive();
        }

        return true;
    }

    private Tokens issueTokens(User user) {

        return new Tokens(
            "Bearer",
            jwt.generateAccessToken(user),
            jwt.generateRefreshToken(user),
            accessExpiry / 1000
        );
    }

    @Override
    @Transactional(readOnly = true)
    public Tokens login(String email, String password) {

        if (email == null || password == null) {
            throw unauthorized();
        }

        User user = users.findByEmailIgnoreCase(
            email.trim().toLowerCase(Locale.ROOT)
        ).orElseThrow(this::unauthorized);

        if (!enabled(user) ||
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

        if (refreshToken == null ||
            refreshToken.isBlank()) {
            throw unauthorized();
        }

        String email;

        try {
            email = jwt.extractEmail(refreshToken);
        } catch (Exception ex) {
            throw unauthorized();
        }

        User user = users.findByEmailIgnoreCase(email)
            .orElseThrow(this::unauthorized);

        if (!enabled(user) ||
            !jwt.validate(refreshToken, user, "refresh")) {
            throw unauthorized();
        }

        // Invalidate all previously issued tokens.
        user.setTokenVersion(
            user.getTokenVersion() + 1
        );

        users.saveAndFlush(user);

        return issueTokens(user);
    }
}
