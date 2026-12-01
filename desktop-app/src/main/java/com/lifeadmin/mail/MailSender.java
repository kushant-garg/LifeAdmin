package com.lifeadmin.mail;

/** Sends a plain-text email. Kept as an interface so tests and dev mode don't need a real mail server. */
public interface MailSender {

    /**
     * Sends the message. This can take a few seconds, so never call it on the
     * JavaFX thread (OtpService runs it on a background thread).
     *
     * @throws MailSendException with a user-friendly message if sending fails
     */
    void send(String to, String subject, String body);

    /** True when no real email leaves the computer (dev mode). */
    default boolean isDevMode() {
        return false;
    }
}
