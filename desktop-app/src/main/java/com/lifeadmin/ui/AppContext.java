package com.lifeadmin.ui;

import com.lifeadmin.mail.MailSender;
import com.lifeadmin.service.ChoreService;
import com.lifeadmin.service.DocumentService;
import com.lifeadmin.service.OtpService;
import com.lifeadmin.service.Session;
import com.lifeadmin.service.UserService;
import com.lifeadmin.util.Config;
import javafx.application.HostServices;

/** Everything the screens need, created once at start-up and passed around. */
public record AppContext(Config config, Session session, UserService users, OtpService otp, MailSender mail,
                         ChoreService chores, DocumentService documents, HostServices host) {
}
