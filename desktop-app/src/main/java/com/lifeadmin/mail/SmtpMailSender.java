package com.lifeadmin.mail;

import jakarta.mail.Authenticator;
import jakarta.mail.AuthenticationFailedException;
import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.PasswordAuthentication;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;

import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import java.util.Properties;

/**
 * Sends email through an SMTP server with Jakarta Mail (Eclipse Angus).
 * For Gmail: smtp.gmail.com, port 587, STARTTLS, and a 16-character
 * <em>app password</em> (not your normal Gmail password). All of these come
 * from config.properties.
 */
public class SmtpMailSender implements MailSender {

    /** SMTP connection settings. The password is never printed. */
    public record Settings(String host, int port, boolean startTls, String username, String password,
                           String fromAddress, String fromName) {
        @Override
        public String toString() {
            return "SMTP " + username + "@" + host + ":" + port;
        }
    }

    private final Settings settings;
    private final Session session;

    public SmtpMailSender(Settings settings) {
        this.settings = settings;
        Properties props = new Properties();
        props.put("mail.smtp.host", settings.host());
        props.put("mail.smtp.port", String.valueOf(settings.port()));
        props.put("mail.smtp.auth", "true");
        props.put("mail.smtp.starttls.enable", String.valueOf(settings.startTls()));
        props.put("mail.smtp.starttls.required", String.valueOf(settings.startTls()));
        props.put("mail.smtp.connectiontimeout", "15000");
        props.put("mail.smtp.timeout", "15000");
        props.put("mail.smtp.writetimeout", "15000");
        this.session = Session.getInstance(props, new Authenticator() {
            @Override
            protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication(settings.username(), settings.password());
            }
        });
    }

    @Override
    public void send(String to, String subject, String body) {
        try {
            MimeMessage msg = new MimeMessage(session);
            msg.setFrom(new InternetAddress(settings.fromAddress(), settings.fromName(), StandardCharsets.UTF_8.name()));
            msg.setRecipients(Message.RecipientType.TO, InternetAddress.parse(to, true));
            msg.setSubject(subject, StandardCharsets.UTF_8.name());
            msg.setText(body, StandardCharsets.UTF_8.name());
            Transport.send(msg);
        } catch (AuthenticationFailedException e) {
            throw new MailSendException("The email account in config.properties was rejected. "
                    + "Check mail.smtp.username and the app password.", e);
        } catch (MessagingException | UnsupportedEncodingException e) {
            throw new MailSendException("Couldn't send the email. Check your internet connection and try again.", e);
        }
    }
}
