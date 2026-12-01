package com.lifeadmin;

import com.lifeadmin.dao.ChoreDao;
import com.lifeadmin.dao.Database;
import com.lifeadmin.dao.DocumentDao;
import com.lifeadmin.dao.UserDao;
import com.lifeadmin.service.Session;
import com.lifeadmin.service.UserService;
import com.lifeadmin.util.Config;
import com.lifeadmin.model.Chore;
import com.lifeadmin.ocr.TesseractOcrEngine;
import com.lifeadmin.service.AppPaths;
import com.lifeadmin.service.ChoreService;
import com.lifeadmin.service.DocumentService;
import com.lifeadmin.ui.Alerts;
import com.lifeadmin.ui.DashboardView;
import com.lifeadmin.ui.Icons;
import com.lifeadmin.ui.Styles;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.time.Clock;
import java.util.List;
import java.util.stream.Collectors;

/** Wires the layers together and opens the main window. */
public class LifeAdminApp extends Application {

    private static final int REMINDER_DAYS = 3;

    private Database database;

    @Override
    public void start(Stage stage) {
        try {
            AppPaths paths = AppPaths.fromSystem();
            Config config = Config.load(paths.home());
            database = Database.open(config.dbUrl(), config.dbUser(), config.dbPassword());
            Clock clock = Clock.systemDefaultZone();

            ChoreDao choreDao = new ChoreDao(database);
            UserService userService = new UserService(new UserDao(database), choreDao, config, clock);
            userService.seedAuthorities();

            Session session = new Session();
            // TEMPORARY (Phase 1): sign in as a local placeholder student until the
            // login screen arrives in Phase 3.
            session.login(userService.localPlaceholderStudent());

            ChoreService choreService = new ChoreService(choreDao, session, clock);
            DocumentService documentService = new DocumentService(new DocumentDao(database), choreService, session,
                    new TesseractOcrEngine(paths.tessdata()), paths.documents());

            DashboardView dashboard = new DashboardView(choreService, documentService, getHostServices());
            Scene scene = new Scene(dashboard, 1280, 780);
            Styles.apply(scene);
            stage.setTitle("LifeAdmin");
            stage.getIcons().addAll(Icons.appIcon(32), Icons.appIcon(64), Icons.appIcon(256));
            stage.setScene(scene);
            stage.setMinWidth(1080);
            stage.setMinHeight(620);
            stage.show();

            Platform.runLater(() -> showReminders(stage, choreService));
        } catch (Exception e) {
            Alerts.error(null, "LifeAdmin could not start", e);
            Platform.exit();
        }
    }

    /** On start-up, list anything overdue or due in the next few days. */
    private void showReminders(Stage stage, ChoreService choreService) {
        List<Chore> urgent = choreService.needingAttention(REMINDER_DAYS);
        if (urgent.isEmpty()) {
            return;
        }
        var today = choreService.today();
        String lines = urgent.stream()
                .map(c -> {
                    long d = c.daysUntilDue(today);
                    String when = d < 0 ? "OVERDUE by " + (-d) + " day(s)" : d == 0 ? "due TODAY" : "due in " + d + " day(s)";
                    return "- " + c.getTitle() + "  (" + when + ")";
                })
                .collect(Collectors.joining("\n"));
        Alerts.warn(stage, "Reminder: " + urgent.size() + " chore(s) need attention", lines);
    }

    @Override
    public void stop() throws Exception {
        if (database != null) {
            database.close();
        }
    }
}
