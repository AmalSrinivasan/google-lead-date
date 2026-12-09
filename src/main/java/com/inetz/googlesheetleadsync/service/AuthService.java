
package com.inetz.googlesheetleadsync.service;

public interface AuthService {

    record Tokens(
        String tokenType,
        String accessToken,
        String refreshToken,
        long expiresIn
    ) {}

    Tokens login(String email, String password);

    Tokens refresh(String refreshToken);

    void logout(String refreshToken);
}
