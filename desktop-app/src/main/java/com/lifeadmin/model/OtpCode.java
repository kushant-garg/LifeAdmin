package com.lifeadmin.model;

import java.time.LocalDateTime;

/**
 * A pending sign-up code. Only the SHA-256 hash of the 6-digit code is kept,
 * never the code itself.
 */
public class OtpCode {

    private String email;
    private String rollNumber;
    private String codeHash;
    private LocalDateTime expiresAt;
    private int attempts;
    private LocalDateTime lastSentAt;

    public OtpCode() {
    }

    public OtpCode(String email, String rollNumber, String codeHash, LocalDateTime expiresAt,
                   int attempts, LocalDateTime lastSentAt) {
        this.email = email;
        this.rollNumber = rollNumber;
        this.codeHash = codeHash;
        this.expiresAt = expiresAt;
        this.attempts = attempts;
        this.lastSentAt = lastSentAt;
    }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getRollNumber() { return rollNumber; }
    public void setRollNumber(String rollNumber) { this.rollNumber = rollNumber; }

    public String getCodeHash() { return codeHash; }
    public void setCodeHash(String codeHash) { this.codeHash = codeHash; }

    public LocalDateTime getExpiresAt() { return expiresAt; }
    public void setExpiresAt(LocalDateTime expiresAt) { this.expiresAt = expiresAt; }

    public int getAttempts() { return attempts; }
    public void setAttempts(int attempts) { this.attempts = attempts; }

    public LocalDateTime getLastSentAt() { return lastSentAt; }
    public void setLastSentAt(LocalDateTime lastSentAt) { this.lastSentAt = lastSentAt; }
}
