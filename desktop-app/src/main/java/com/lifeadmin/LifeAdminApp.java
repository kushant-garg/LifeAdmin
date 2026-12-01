package com.lifeadmin;

import com.lifeadmin.dao.ChoreDao;
import com.lifeadmin.dao.Database;
import com.lifeadmin.dao.DocumentDao;
import com.lifeadmin.dao.OtpDao;
import com.lifeadmin.dao.ProfileDao;
import com.lifeadmin.dao.QrDao;
import com.lifeadmin.service.QrService;
import com.lifeadmin.service.ScanService;
import com.lifeadmin.service.ScanLogService;
import com.lifeadmin.dao.ScanLogDao;
import com.lifeadmin.service.ProfileService;
import com.lifeadmin.dao.UserDao;
import com.lifeadmin.mail.MailSender;
import com.lifeadmin.mail.MailSenders;
import com.lifeadmin.ocr.TesseractOcrEngine;
import com.lifeadmin.service.AppPaths;
import com.lifeadmin.service.ChoreService;
import com.lifeadmin.service.DocumentService;
import com.lifeadmin.service.OtpService;
import com.lifeadmin.service.Session;
import com.lifeadmin.service.UserService;
import com.lifeadmin.ui.Alerts;
import com.lifeadmin.ui.AppContext;
import com.lifeadmin.ui.AppNavigator;
import com.lifeadmin.ui.Icons;
import com.lifeadmin.ui.Styles;
import com.lifeadmin.util.Background;
import com.lifeadmin.util.Config;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

import java.time.Clock;

/** Wires the layers together and opens the window on the login screen. */
public class LifeAdminApp extends Application {

    private Database database;

    @Override
    public void start(Stage stage) {
        try {
            AppPaths paths = AppPaths.fromSystem();
            Config config = Config.load(paths.home());
            database = Database.open(config.dbUrl(), config.dbUser(), config.dbPassword());
            Clock clock = Clock.systemDefaultZone();

            // Data access and business logic
            ChoreDao choreDao = new ChoreDao(database);
            UserService users = new UserService(new UserDao(database), choreDao, config, clock);
            MailSender mail = MailSenders.fromConfig(config);
            OtpService otp = new OtpService(new OtpDao(database), users, mail, OtpService.Settings.from(config),
                    clock, Background.MAIL);
            Session session = new Session();
            ChoreService chores = new ChoreService(choreDao, session, clock);
            TesseractOcrEngine ocr = new TesseractOcrEngine(paths.tessdata());
            DocumentService documents = new DocumentService(new DocumentDao(database), chores, session,
                    ocr, paths.documents());
            ProfileService profiles = new ProfileService(new ProfileDao(database), session, ocr, paths.uploads(), clock);
            QrDao qrDao = new QrDao(database);
            profiles.setOnIdCardRemoved(qrDao::revokeAll);
            QrService qr = new QrService(qrDao, profiles, session, clock, QrService.lifetimeFrom(config));
            ScanService scans = new ScanService(qr, new UserDao(database), new ProfileDao(database), session, clock);
            ScanLogService scanLog = new ScanLogService(new ScanLogDao(database), session);
            scans.setListener(scanLog); // every scan is written to the scan log
            AppContext ctx = new AppContext(config, session, users, otp, mail, chores, documents, profiles, qr,
                    scans, scanLog, new com.lifeadmin.service.ChecklistService(
                            new com.lifeadmin.dao.SubtaskDao(database), chores, session), getHostServices());

            // Create the authority accounts from config.properties (hashing is slow, so in the background).
            // Log-ins also run on the same worker, so they always happen after this.
            Background.run(users::seedAuthorities, created -> { },
                    e -> Alerts.error(stage, "Couldn't create the authority accounts", e));

            Scene scene = new Scene(new StackPane(), 1280, 780);
            Styles.apply(scene);
            stage.setTitle("LifeAdmin");
            stage.getIcons().addAll(Icons.appIcon(32), Icons.appIcon(64), Icons.appIcon(256));
            stage.setScene(scene);
            stage.setMinWidth(1080);
            stage.setMinHeight(640);

            new AppNavigator(stage, scene, ctx).showLogin(null);
            stage.show();
        } catch (Exception e) {
            Alerts.error(null, "LifeAdmin could not start", e);
            Platform.exit();
        }
    }

    @Override
    public void stop() throws Exception {
        if (database != null) {
            database.close();
        }
    }
}
