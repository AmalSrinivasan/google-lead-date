
package com.inetz.googlesheetleadsync.utils;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.web.filter.OncePerRequestFilter;

import com.inetz.googlesheetleadsync.entity.Role;
import com.inetz.googlesheetleadsync.entity.User;
import com.inetz.googlesheetleadsync.repository.UserRepository;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

public class JwtAuthFilter extends OncePerRequestFilter {

    private final JwtService jwt;
    private final UserRepository users;

    public JwtAuthFilter(
            JwtService jwt,
            UserRepository users) {

        this.jwt = jwt;
        this.users = users;
    }

    // Skip JWT verification for public authentication APIs.
    @Override
    protected boolean shouldNotFilter(
            HttpServletRequest request) {

        String path = request.getServletPath();

        return path.equals("/api/auth/login")
            || path.equals("/api/auth/refresh");
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain chain)
            throws IOException, ServletException {

        String header = request.getHeader("Authorization");

        if (header == null ||
                !header.startsWith("Bearer ")) {

            chain.doFilter(request, response);
            return;
        }

        try {
            String token = header.substring(7).trim();

            String email = jwt.extractEmail(token);

            User user = users.findByEmailIgnoreCase(email)
                .orElse(null);

            if (user != null
                    && jwt.validate(token, user, "access")
                    && isEnabled(user)) {

                List<SimpleGrantedAuthority> authorities =
                    new ArrayList<>();

                authorities.add(
                    new SimpleGrantedAuthority(
                        "ROLE_" + user.getRole().name()
                    )
                );

                user.getPermissions().forEach(permission ->
                    authorities.add(
                        new SimpleGrantedAuthority(
                            permission.name()
                        )
                    )
                );

                var authentication =
                    new UsernamePasswordAuthenticationToken(
                        user.getId(),
                        null,
                        authorities
                    );

                authentication.setDetails(
                    new WebAuthenticationDetailsSource()
                        .buildDetails(request)
                );

                SecurityContextHolder.getContext()
                    .setAuthentication(authentication);
            }

        } catch (Exception ex) {
            SecurityContextHolder.clearContext();
        }

        chain.doFilter(request, response);
    }

    private boolean isEnabled(User user) {

        if (!user.isActive()) {
            return false;
        }

        if (user.getRole() == Role.COUNSELLOR) {

            return user.getCounsellor() != null
                && user.getCounsellor().isActive();
        }

        return true;
    }
}
