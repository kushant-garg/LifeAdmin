package com.lifeadmin.mail;

import com.lifeadmin.util.Config;

/** Picks the mail sender from config.properties. */
public final class MailSenders {

    private MailSenders() {
    }

    /**
     * {@code mail.mode=smtp} with a username and app password gives a real
     * SMTP sender; anything else gives dev mode (no email is sent).
     */
    public static MailSender fromConfig(Config config) {
        String mode = config.get("mail.mode", "dev");
        String user = config.get("mail.smtp.username", "");
        String password = config.get("mail.smtp.app.password", "").replace(" ", "");
        if (!mode.equalsIgnoreCase("smtp") || user.isEmpty() || password.isEmpty()) {
            return new DevMailSender();
        }
        return new SmtpMailSender(new SmtpMailSender.Settings(
                config.get("mail.smtp.host", "smtp.gmail.com"),
                config.getInt("mail.smtp.port", 587),
                Boolean.parseBoolean(config.get("mail.smtp.starttls", "true")),
                user,
                password,
                config.get("mail.from", user),
                config.get("mail.from.name", "LifeAdmin")));
    }
}
