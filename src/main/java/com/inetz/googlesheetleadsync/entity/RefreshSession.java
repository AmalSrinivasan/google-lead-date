package com.inetz.googlesheetleadsync.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import java.time.Instant;

@Entity
public class RefreshSession {

    @Id
    @Column(length = 64)
    private String tokenHash;

    @Column(nullable = false)
    private Long userId;

    @Column(nullable = false)
    private int tokenVersion;

    @Column(nullable = false)
    private Instant expiresAt;

    protected RefreshSession() {}

    public RefreshSession(String tokenHash, Long userId, int tokenVersion, Instant expiresAt) {
        this.tokenHash = tokenHash;
        this.userId = userId;
        this.tokenVersion = tokenVersion;
        this.expiresAt = expiresAt;
    }

    public Long getUserId() { return userId; }
    public int getTokenVersion() { return tokenVersion; }
    public Instant getExpiresAt() { return expiresAt; }
}
