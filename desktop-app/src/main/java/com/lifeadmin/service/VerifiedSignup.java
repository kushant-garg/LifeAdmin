package com.lifeadmin.service;

import java.time.LocalDateTime;

/**
 * Proof that a student typed the right email code. Only OtpService can create
 * one (package-private constructor), and UserService accepts it once, within
 * a few minutes, to create the account with a password.
 */
public final class VerifiedSignup {

    private final String email;
    private final String rollNumber;
    private final LocalDateTime validUntil;
    private boolean used;

    VerifiedSignup(String email, String rollNumber, LocalDateTime validUntil) {
        this.email = email;
        this.rollNumber = rollNumber;
        this.validUntil = validUntil;
    }

    public String email() {
        return email;
    }

    public String rollNumber() {
        return rollNumber;
    }

    LocalDateTime validUntil() {
        return validUntil;
    }

    boolean isUsed() {
        return used;
    }

    void markUsed() {
        used = true;
    }
}
