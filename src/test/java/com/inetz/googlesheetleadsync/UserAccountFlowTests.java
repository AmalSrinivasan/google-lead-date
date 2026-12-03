package com.inetz.googlesheetleadsync;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.inetz.googlesheetleadsync.entity.Role;
import com.inetz.googlesheetleadsync.entity.User;
import com.inetz.googlesheetleadsync.repository.UserRepository;
import com.inetz.googlesheetleadsync.security.AccessService;
import com.inetz.googlesheetleadsync.serviceimpl.AuthServiceImpl;
import com.inetz.googlesheetleadsync.utils.JwtService;

class UserAccountFlowTests {
    @Test
    void counsellorCanLogInWithOnlyAUserAccount() {
        UserRepository users = mock(UserRepository.class);
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        JwtService jwt = mock(JwtService.class);
        User user = User.builder().id(42L).email("c@example.com")
            .password("hash").role(Role.COUNSELLOR).active(true).build();
        when(users.findByEmailIgnoreCase("c@example.com")).thenReturn(Optional.of(user));
        when(encoder.matches("password", "hash")).thenReturn(true);
        when(jwt.generateAccessToken(user)).thenReturn("access");
        when(jwt.generateRefreshToken(user)).thenReturn("refresh");

        var tokens = new AuthServiceImpl(users, encoder, jwt, 60000)
            .login("c@example.com", "password");

        assertEquals("access", tokens.accessToken());
    }

    @Test
    void ownershipUsesUserIdAndRejectsAdministratorAsCounsellor() {
        UserRepository users = mock(UserRepository.class);
        User user = User.builder().id(42L).role(Role.COUNSELLOR).active(true).build();
        when(users.findById(42L)).thenReturn(Optional.of(user));
        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken(42L, null));
        try {
            AccessService access = new AccessService(users, null);
            assertEquals(42L, access.currentCounsellorId());
            user.setRole(Role.ADMIN);
            assertThrows(AccessDeniedException.class, access::currentCounsellorId);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }
}
