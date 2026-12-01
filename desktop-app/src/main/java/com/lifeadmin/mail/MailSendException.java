package com.lifeadmin.mail;

/** Sending an email failed. The message is safe to show the user. */
public class MailSendException extends RuntimeException {

    public MailSendException(String message, Throwable cause) {
        super(message, cause);
    }
}
