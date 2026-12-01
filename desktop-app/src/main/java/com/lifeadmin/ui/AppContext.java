package com.lifeadmin.ui;

import com.lifeadmin.mail.MailSender;
import com.lifeadmin.service.ChoreService;
import com.lifeadmin.service.DocumentService;
import com.lifeadmin.service.OtpService;
import com.lifeadmin.service.ProfileService;
import com.lifeadmin.service.QrService;
import com.lifeadmin.service.ScanLogService;
import com.lifeadmin.service.ScanService;
import com.lifeadmin.service.Session;
import com.lifeadmin.service.UserService;
import com.lifeadmin.util.Config;
import javafx.application.HostServices;

import java.util.Arrays;
import java.util.List;

/** Everything the screens need, created once at start-up and passed around. */
public record AppContext(Config config, Session session, UserService users, OtpService otp, MailSender mail,
                         ChoreService chores, DocumentService documents, ProfileService profiles,
                         QrService qr, ScanService scans, ScanLogService scanLog, com.lifeadmin.service.ChecklistService checklist,
                         HostServices host) {

    /** Hostel names for the profile picker, from college.hostels in config.properties (comma separated). */
    public List<String> hostels() {
        String list = config.get("college.hostels",
                "Hostel A,Hostel B,Hostel C,Hostel D,Hostel E,Hostel F,Hostel G,Hostel H,Hostel I,Hostel J,"
                + "Hostel K,Hostel L,Hostel M,Hostel N,Hostel O,Hostel P,Hostel Q,Day scholar");
        return Arrays.stream(list.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }
}
