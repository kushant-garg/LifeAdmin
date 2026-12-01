package com.lifeadmin;

import com.icegreen.greenmail.util.GreenMail;
import com.icegreen.greenmail.util.GreenMailUtil;
import com.icegreen.greenmail.util.ServerSetupTest;
import com.lifeadmin.mail.DevMailSender;
import com.lifeadmin.mail.MailSendException;
import com.lifeadmin.mail.MailSenders;
import com.lifeadmin.mail.SmtpMailSender;
import com.lifeadmin.util.Config;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Sends real SMTP traffic, but only to GreenMail, a fake mail server running inside this test. */
class SmtpMailSenderTest {

    @TempDir
    Path temp;

    private GreenMail server;

    @BeforeEach
    void start() {
        server = new GreenMail(ServerSetupTest.SMTP.dynamicPort());
        server.setUser("lifeadmin.sender@test.local", "sender", "app-password-123");
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop();
    }

    private SmtpMailSender sender(String password) {
        return new SmtpMailSender(new SmtpMailSender.Settings("127.0.0.1", server.getSmtp().getPort(), false,
                "sender", password, "lifeadmin.sender@test.local", "LifeAdmin"));
    }

    @Test
    void deliversTheMessage() throws Exception {
        sender("app-password-123").send("asha@thapar.edu", "Your LifeAdmin sign-up code: 123456",
                "Your LifeAdmin sign-up code is: 123456");

        assertTrue(server.waitForIncomingEmail(5000, 1));
        MimeMessage got = server.getReceivedMessages()[0];
        assertEquals("Your LifeAdmin sign-up code: 123456", got.getSubject());
        assertEquals("asha@thapar.edu", got.getAllRecipients()[0].toString());
        assertTrue(got.getFrom()[0].toString().contains("LifeAdmin"));
        assertTrue(GreenMailUtil.getBody(got).contains("123456"));
    }

    @Test
    void wrongAppPasswordGivesAClearMessage() {
        MailSendException e = assertThrows(MailSendException.class,
                () -> sender("wrong-password").send("asha@thapar.edu", "s", "b"));
        assertTrue(e.getMessage().contains("app password"), e.getMessage());
    }

    @Test
    void configPicksDevModeUnlessSmtpIsFullySetUp() {
        Properties p = new Properties();
        assertInstanceOf(DevMailSender.class, MailSenders.fromConfig(Config.of(p, temp)), "no config = dev mode");

        p.setProperty("mail.mode", "smtp");
        p.setProperty("mail.smtp.username", "someone@gmail.com");
        assertInstanceOf(DevMailSender.class, MailSenders.fromConfig(Config.of(p, temp)), "no password = dev mode");

        p.setProperty("mail.smtp.app.password", "abcd efgh ijkl mnop");
        assertInstanceOf(SmtpMailSender.class, MailSenders.fromConfig(Config.of(p, temp)));
    }
}
