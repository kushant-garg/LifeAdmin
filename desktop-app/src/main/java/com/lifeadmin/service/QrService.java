package com.lifeadmin.service;

import com.lifeadmin.dao.QrDao;
import com.lifeadmin.model.Role;
import com.lifeadmin.model.User;
import com.lifeadmin.util.Config;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Optional;

/**
 * The student's identity QR. The QR holds only a random token (no name, no
 * roll number). The token is valid for a short time, making a new one
 * cancels the old one, and only its SHA-256 hash is stored.
 */
public class QrService {

    /** Every LifeAdmin QR starts with this, so guards can tell it apart from other QR codes. */
    public static final String PREFIX = "LIFEADMIN:";
    private static final int TOKEN_BYTES = 32; // 256 bits: impossible to guess
    private static final SecureRandom RANDOM = new SecureRandom();

    /** A freshly made QR: what to put in the code and when it stops working. */
    public record IssuedQr(String payload, LocalDateTime expiresAt, Duration lifetime) {
    }

    private final QrDao dao;
    private final ProfileService profiles;
    private final Session session;
    private final Clock clock;
    private final Duration lifetime;

    public QrService(QrDao dao, ProfileService profiles, Session session, Clock clock, Duration lifetime) {
        this.dao = dao;
        this.profiles = profiles;
        this.session = session;
        this.clock = clock;
        this.lifetime = lifetime;
    }

    public static Duration lifetimeFrom(Config c) {
        return Duration.ofSeconds(Math.max(30, c.getInt("qr.token.seconds", 120)));
    }

    /**
     * Makes a new QR for the logged-in student. Their ID card must be
     * uploaded first; every earlier QR of theirs stops working.
     */
    public IssuedQr generateMyQr() {
        User me = session.require(Role.STUDENT);
        profiles.requireReadyForQr();
        LocalDateTime now = LocalDateTime.now(clock);
        dao.deleteExpiredBefore(now.minusDays(1));
        dao.revokeAll(me.getId());

        byte[] raw = new byte[TOKEN_BYTES];
        RANDOM.nextBytes(raw);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
        LocalDateTime expires = now.plus(lifetime);
        dao.insert(hash(token), me.getId(), now, expires);
        return new IssuedQr(PREFIX + token, expires, lifetime);
    }

    /** Stops the logged-in student's current QR from working (e.g. when they close it). */
    public void revokeMine() {
        dao.revokeAll(session.require(Role.STUDENT).getId());
    }

    /**
     * Pulls the token out of whatever was scanned or typed. Accepts the full
     * "LIFEADMIN:..." text or the bare token; empty if it isn't one of ours.
     */
    public static Optional<String> extractToken(String scanned) {
        if (scanned == null) {
            return Optional.empty();
        }
        String s = scanned.trim();
        if (s.toUpperCase(Locale.ROOT).startsWith(PREFIX)) {
            s = s.substring(PREFIX.length()).trim();
        }
        return s.matches("[A-Za-z0-9_-]{43}") ? Optional.of(s) : Optional.empty();
    }

    /** Looks up a token (used by the authority scan service). */
    public Optional<QrDao.QrRecord> lookup(String token) {
        return dao.find(hash(token));
    }

    static String hash(String token) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.US_ASCII));
            return HexFormat.of().formatHex(d);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
