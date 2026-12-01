package com.lifeadmin.mail;

import java.util.function.Consumer;

/**
 * Dev mode: no email leaves the computer. The message is printed to the
 * console and handed to a listener, so the sign-up screen can show the code
 * while an SMTP account is not set up yet (or during a lab demo).
 */
public class DevMailSender implements MailSender {

    /** A message that would have been sent. */
    public record Message(String to, String subject, String body) {
    }

    private volatile Message last;
    private volatile Consumer<Message> listener = m -> { };

    @Override
    public void send(String to, String subject, String body) {
        Message m = new Message(to, subject, body);
        last = m;
        System.out.println("[LifeAdmin dev mail] To: " + to + " | " + subject + "\n" + body);
        listener.accept(m);
    }

    @Override
    public boolean isDevMode() {
        return true;
    }

    /** The most recent message, or null. */
    public Message lastMessage() {
        return last;
    }

    /** Called (on the sending thread) for each message, e.g. to show the code on screen. */
    public void setListener(Consumer<Message> listener) {
        this.listener = listener == null ? m -> { } : listener;
    }
}
