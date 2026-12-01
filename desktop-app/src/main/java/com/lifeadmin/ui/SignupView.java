package com.lifeadmin.ui;

import com.lifeadmin.mail.DevMailSender;
import com.lifeadmin.model.User;
import com.lifeadmin.service.OtpService;
import com.lifeadmin.service.UserService;
import com.lifeadmin.service.ValidationException;
import com.lifeadmin.service.VerifiedSignup;
import com.lifeadmin.util.Background;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.time.Instant;
import java.util.Arrays;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Student sign-up in three steps:
 * 1. college email + roll number, 2. the 6-digit email code, 3. a password.
 * All database and email work runs in the background.
 */
public class SignupView extends StackPane {

    private final AppContext ctx;
    private final AppNavigator nav;
    private final StackPane stepArea = new StackPane();
    private final Region[] progress = {new Region(), new Region(), new Region()};
    private final Label stepLabel = new Label();

    // step 1
    private final TextField email = new TextField();
    private final TextField roll = new TextField();
    private final Label step1Error = AuthLayout.note("error", Icons.ALERT);
    private final Button sendButton = AuthLayout.primary("Send code");

    // step 2
    private final Label sentTo = new Label();
    private final CodeInput code = new CodeInput();
    private final Label timers = new Label();
    private final Hyperlink resend = new Hyperlink("Send a new code");
    private final Label devNote = AuthLayout.note("dev", Icons.FLASK);
    private final Label step2Error = AuthLayout.note("error", Icons.ALERT);
    private final Button verifyButton = AuthLayout.primary("Verify");
    private final Timeline ticker = new Timeline(new KeyFrame(Duration.seconds(1), e -> updateTimers()));
    private Instant codeSentAt;

    // step 3
    private final PasswordField password = new PasswordField();
    private final PasswordField confirm = new PasswordField();
    private final Label ruleLength = rule("8 or more characters");
    private final Label ruleMix = rule("A letter and a number");
    private final Label ruleMatch = rule("Both passwords match");
    private final Label step3Error = AuthLayout.note("error", Icons.ALERT);
    private final Button createButton = AuthLayout.primary("Create account");

    private String cleanEmail;
    private VerifiedSignup proof;

    public SignupView(AppContext ctx, AppNavigator nav) {
        this.ctx = ctx;
        this.nav = nav;
        ticker.setCycleCount(Timeline.INDEFINITE);

        for (Region r : progress) {
            r.getStyleClass().add("progress-seg");
            HBox.setHgrow(r, Priority.ALWAYS);
        }
        HBox bar = new HBox(6, progress);
        stepLabel.getStyleClass().add("step-label");
        VBox.setMargin(stepLabel, new Insets(10, 0, 0, 0));

        VBox form = new VBox(bar, stepLabel, stepArea);
        form.getStyleClass().add("auth-form");
        form.setMaxHeight(USE_PREF_SIZE);
        getChildren().add(AuthLayout.wrap(form));

        // In dev mode no email is sent, so show the code on screen instead.
        if (ctx.mail() instanceof DevMailSender dev) {
            dev.setListener(m -> Platform.runLater(() -> AuthLayout.setNote(devNote,
                    "Dev mode: no email was sent. Your code is " + extractCode(m.body()))));
        }
        showStep1();
    }

    // ================================================================== step 1

    private void showStep1() {
        ticker.stop();
        setProgress(1);
        Label title = title("Create your account");
        Label sub = new Label("Students only. Staff accounts are set up by the college.");
        sub.getStyleClass().add("muted");
        sub.setWrapText(true);

        email.setId("signup-email");
        email.setPromptText("you@" + ctx.config().collegeDomain());
        roll.setId("signup-roll");
        roll.setPromptText("102203001");
        Label hint = new Label("Must end in @" + ctx.config().collegeDomain());
        hint.getStyleClass().addAll("muted", "small");
        VBox.setMargin(hint, new Insets(4, 0, 0, 0));

        sendButton.setId("send-code-button");
        sendButton.setDefaultButton(true);
        sendButton.setOnAction(e -> sendCode(false));
        email.textProperty().addListener((o, a, b) -> AuthLayout.setNote(step1Error, null));
        roll.textProperty().addListener((o, a, b) -> AuthLayout.setNote(step1Error, null));

        show(new VBox(title, sub,
                AuthLayout.fieldLabel("College email"), email, hint,
                AuthLayout.fieldLabel("Roll number"), roll,
                step1Error, sendButton, backToLogin()), email);
    }

    /** Requests a code. {@code again} = the Resend link on step 2. */
    private void sendCode(boolean again) {
        Button busyButton = again ? verifyButton : sendButton;
        String idle = again ? "Verify" : "Send code";
        Label errorNote = again ? step2Error : step1Error;
        AuthLayout.setBusy(busyButton, true, idle);
        resend.setDisable(true);
        String mail = email.getText();
        String rollNo = roll.getText();
        // The input checks and database run on the worker; the email itself on the mail thread.
        Background.run(() -> ctx.otp().requestSignupCode(mail, rollNo), future -> {
            if (!again) {
                AuthLayout.setBusy(busyButton, true, idle); // keep spinning until the email is sent
            }
            future.whenComplete((ok, err) -> Platform.runLater(() -> {
                AuthLayout.setBusy(busyButton, false, idle);
                if (err != null) {
                    AuthLayout.setNote(errorNote, Background.unwrap(err).getMessage());
                    resend.setDisable(false);
                    return;
                }
                cleanEmail = mail.trim().toLowerCase();
                codeSentAt = Instant.now();
                if (again) {
                    code.clear();
                    code.focusFirst();
                    AuthLayout.setNote(step2Error, null);
                    updateTimers();
                } else {
                    showStep2();
                }
            }));
        }, e -> {
            AuthLayout.setBusy(busyButton, false, idle);
            resend.setDisable(false);
            AuthLayout.setNote(errorNote, message(e));
        });
    }

    // ================================================================== step 2

    private void showStep2() {
        setProgress(2);
        Label title = title("Check your email");
        sentTo.setText("We sent a 6-digit code to " + cleanEmail);
        sentTo.getStyleClass().add("muted");
        sentTo.setWrapText(true);
        VBox.setMargin(code, new Insets(16, 0, 6, 0));
        code.setOnComplete(this::verify);
        timers.getStyleClass().addAll("muted", "small");
        resend.setId("resend-link");
        resend.setOnAction(e -> sendCode(true));
        HBox timerRow = new HBox(8, timers, resend);
        timerRow.setAlignment(Pos.CENTER_LEFT);
        verifyButton.setId("verify-button");
        verifyButton.setDefaultButton(true);
        verifyButton.setOnAction(e -> verify());
        Hyperlink change = new Hyperlink("Use a different email");
        change.setOnAction(e -> showStep1());
        HBox changeRow = new HBox(change);
        changeRow.setAlignment(Pos.CENTER);
        VBox.setMargin(changeRow, new Insets(14, 0, 0, 0));

        AuthLayout.setNote(step2Error, null);
        show(new VBox(title, sentTo, code, timerRow, devNote, step2Error, verifyButton, changeRow), null);
        code.clear();
        code.focusFirst();
        updateTimers();
        ticker.playFromStart();
    }

    private void updateTimers() {
        if (codeSentAt == null) {
            return;
        }
        OtpService.Settings s = ctx.otp().settings();
        long elapsed = java.time.Duration.between(codeSentAt, Instant.now()).toSeconds();
        long expiresIn = Math.max(0, s.expiry().toSeconds() - elapsed);
        long resendIn = Math.max(0, s.resendCooldown().toSeconds() - elapsed);
        String expiry = expiresIn > 0
                ? String.format("Expires in %d:%02d", expiresIn / 60, expiresIn % 60)
                : "Code expired";
        timers.setText(expiry + (resendIn > 0 ? "  ·  New code in " + resendIn + " s" : "  ·"));
        resend.setVisible(resendIn == 0);
        resend.setManaged(resendIn == 0);
        resend.setDisable(false);
    }

    private void verify() {
        if (!code.isComplete()) {
            AuthLayout.setNote(step2Error, "Enter all 6 digits.");
            return;
        }
        String entered = code.getCode();
        AuthLayout.setBusy(verifyButton, true, "Verify");
        Background.run(() -> ctx.otp().verifySignupCode(cleanEmail, entered), (VerifiedSignup p) -> {
            AuthLayout.setBusy(verifyButton, false, "Verify");
            proof = p;
            ticker.stop();
            showStep3();
        }, e -> {
            AuthLayout.setBusy(verifyButton, false, "Verify");
            AuthLayout.setNote(step2Error, message(e));
            code.clear();
            code.focusFirst();
        });
    }

    // ================================================================== step 3

    private void showStep3() {
        setProgress(3);
        Label title = title("Choose a password");
        Label verified = AuthLayout.note("success", Icons.CHECK_CIRCLE);
        AuthLayout.setNote(verified, "Email verified: " + cleanEmail);
        password.setId("signup-password");
        confirm.setId("signup-confirm");
        password.setPromptText("At least 8 characters");
        confirm.setPromptText("Type it again");
        VBox rules = new VBox(3, ruleLength, ruleMix, ruleMatch);
        VBox.setMargin(rules, new Insets(10, 0, 0, 0));
        password.textProperty().addListener((o, a, b) -> updateRules());
        confirm.textProperty().addListener((o, a, b) -> updateRules());
        createButton.setId("create-account-button");
        createButton.setDefaultButton(true);
        createButton.setOnAction(e -> createAccount());
        updateRules();
        show(new VBox(title, verified,
                AuthLayout.fieldLabel("Password"), AuthLayout.passwordWithEye(password),
                AuthLayout.fieldLabel("Confirm password"), confirm,
                rules, step3Error, createButton), password);
    }

    private void updateRules() {
        String p = password.getText();
        boolean len = p.length() >= UserService.MIN_PASSWORD_LENGTH;
        boolean mix = p.chars().anyMatch(Character::isLetter) && p.chars().anyMatch(Character::isDigit);
        boolean match = !p.isEmpty() && p.equals(confirm.getText());
        setRule(ruleLength, len);
        setRule(ruleMix, mix);
        setRule(ruleMatch, match);
        createButton.setDisable(!(len && mix && match));
        AuthLayout.setNote(step3Error, null);
    }

    private void createAccount() {
        char[] pw = password.getText().toCharArray();
        AuthLayout.setBusy(createButton, true, "Create account");
        Background.run(() -> {
            try {
                return ctx.users().completeSignup(proof, pw);
            } finally {
                Arrays.fill(pw, '\0');
            }
        }, (User user) -> {
            password.clear();
            confirm.clear();
            nav.loggedIn(user);
        }, e -> {
            AuthLayout.setBusy(createButton, false, "Create account");
            AuthLayout.setNote(step3Error, message(e));
        });
    }

    // ================================================================== helpers

    private void show(VBox content, Node focus) {
        stepArea.getChildren().setAll(content);
        if (focus != null) {
            Platform.runLater(focus::requestFocus);
        }
    }

    private void setProgress(int step) {
        for (int i = 0; i < progress.length; i++) {
            progress[i].getStyleClass().remove("on");
            if (i < step) {
                progress[i].getStyleClass().add("on");
            }
        }
        stepLabel.setText("Step " + step + " of 3");
    }

    private Hyperlink backToLoginLink() {
        Hyperlink back = new Hyperlink("Back to log in");
        back.setId("back-to-login");
        back.setOnAction(e -> {
            ticker.stop();
            nav.showLogin(null);
        });
        return back;
    }

    private HBox backToLogin() {
        HBox row = new HBox(backToLoginLink());
        row.setAlignment(Pos.CENTER);
        VBox.setMargin(row, new Insets(14, 0, 0, 0));
        return row;
    }

    private static Label title(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("auth-title");
        return l;
    }

    private static Label rule(String text) {
        Label l = new Label(text, Icons.of(Icons.CHECK, 13));
        l.getStyleClass().add("rule");
        return l;
    }

    private static void setRule(Label rule, boolean ok) {
        rule.getStyleClass().remove("ok");
        if (ok) {
            rule.getStyleClass().add("ok");
        }
    }

    private static String message(Throwable e) {
        return e instanceof ValidationException || e instanceof com.lifeadmin.mail.MailSendException
                ? e.getMessage() : "Something went wrong: " + e.getMessage();
    }

    private static String extractCode(String body) {
        Matcher m = Pattern.compile("\\b(\\d{6})\\b").matcher(body);
        return m.find() ? m.group(1) : "(see console)";
    }

    /** Stops the countdown when leaving this screen. */
    public void dispose() {
        ticker.stop();
        if (ctx.mail() instanceof DevMailSender dev) {
            dev.setListener(null);
        }
    }
}
