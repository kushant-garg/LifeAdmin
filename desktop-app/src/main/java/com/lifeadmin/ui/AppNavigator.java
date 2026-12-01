package com.lifeadmin.ui;

import com.lifeadmin.model.Chore;
import com.lifeadmin.model.User;
import com.lifeadmin.util.Background;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Switches the window between screens: login, sign-up, and the home screen
 * for the logged-in user's role (STUDENT -> dashboard, AUTHORITY -> scan).
 */
public class AppNavigator {

    private static final int REMINDER_DAYS = 3;

    private final Stage stage;
    private final Scene scene;
    private final AppContext ctx;
    private SignupView signup;

    public AppNavigator(Stage stage, Scene scene, AppContext ctx) {
        this.stage = stage;
        this.scene = scene;
        this.ctx = ctx;
    }

    public void showLogin(String prefillEmail) {
        disposeSignup();
        setRoot(new LoginView(ctx, this, prefillEmail));
    }

    public void showSignup() {
        disposeSignup();
        signup = new SignupView(ctx, this);
        setRoot(signup);
    }

    /** Called after a successful login or sign-up. */
    public void loggedIn(User user) {
        disposeSignup();
        ctx.session().login(user);
        if (user.isAuthority()) {
            setRoot(new AuthorityHomeView(ctx, user, this::logout));
        } else {
            setRoot(new DashboardView(ctx, user, this::logout));
            showReminders();
        }
    }

    public void logout() {
        String email = ctx.session().currentUser().map(User::getEmail).orElse(null);
        ctx.session().logout();
        showLogin(email);
    }

    private void setRoot(Parent root) {
        Styles.applyTheme(root);
        scene.setRoot(root);
    }

    private void disposeSignup() {
        if (signup != null) {
            signup.dispose();
            signup = null;
        }
    }

    /** After a student logs in, list anything overdue or due in the next few days. */
    private void showReminders() {
        Background.run(() -> ctx.chores().needingAttention(REMINDER_DAYS), (List<Chore> urgent) -> {
            if (urgent.isEmpty()) {
                return;
            }
            LocalDate today = ctx.chores().today();
            String lines = urgent.stream().map(c -> {
                long d = c.daysUntilDue(today);
                String when = d < 0 ? "overdue by " + (-d) + (d == -1 ? " day" : " days")
                        : d == 0 ? "due today" : "due in " + d + (d == 1 ? " day" : " days");
                return "• " + c.getTitle() + " (" + when + ")";
            }).collect(Collectors.joining("\n"));
            Alerts.warn(stage, urgent.size() == 1 ? "1 chore needs attention"
                    : urgent.size() + " chores need attention", lines);
        }, e -> { /* reminders are a nice-to-have; ignore failures */ });
    }
}
