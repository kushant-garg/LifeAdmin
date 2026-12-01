package com.lifeadmin.ui;

import com.lifeadmin.model.User;
import com.lifeadmin.service.ValidationException;
import com.lifeadmin.util.Background;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/** The first screen: students and authorities log in here. */
public class LoginView extends StackPane {

    private static final String BUTTON_TEXT = "Log in";

    private final AppContext ctx;
    private final AppNavigator nav;
    private final TextField email = new TextField();
    private final PasswordField password = new PasswordField();
    private final Label error = AuthLayout.note("error", Icons.ALERT);
    private final Button loginButton = AuthLayout.primary(BUTTON_TEXT);

    public LoginView(AppContext ctx, AppNavigator nav, String prefillEmail) {
        this.ctx = ctx;
        this.nav = nav;

        Label title = new Label("Log in");
        title.getStyleClass().add("auth-title");
        Label subtitle = new Label("Students and staff use the same screen.");
        subtitle.getStyleClass().add("muted");

        email.setId("login-email");
        email.setPromptText("you@" + ctx.config().collegeDomain());
        if (prefillEmail != null) {
            email.setText(prefillEmail);
        }
        password.setId("login-password");
        password.setPromptText("Your password");
        loginButton.setId("login-button");
        loginButton.setDefaultButton(true); // Enter logs in
        loginButton.setOnAction(e -> login());

        Label newHere = new Label("New student?");
        newHere.getStyleClass().add("muted");
        Hyperlink signup = new Hyperlink("Create an account");
        signup.setId("go-signup");
        signup.setOnAction(e -> nav.showSignup());
        HBox signupRow = new HBox(4, newHere, signup);
        signupRow.setAlignment(Pos.CENTER);
        VBox.setMargin(signupRow, new Insets(16, 0, 0, 0));

        VBox form = new VBox(title, subtitle,
                AuthLayout.fieldLabel("College email"), email,
                AuthLayout.fieldLabel("Password"), AuthLayout.passwordWithEye(password),
                error, loginButton, signupRow);
        form.getStyleClass().add("auth-form");
        form.setMaxHeight(USE_PREF_SIZE);

        getChildren().add(AuthLayout.wrap(form));
        // Clear the error as soon as the user edits either field.
        email.textProperty().addListener((o, a, b) -> AuthLayout.setNote(error, null));
        password.textProperty().addListener((o, a, b) -> AuthLayout.setNote(error, null));
        sceneProperty().addListener((o, old, scene) -> {
            if (scene != null) {
                (email.getText().isEmpty() ? email : password).requestFocus();
            }
        });
    }

    private void login() {
        String mail = email.getText();
        char[] pw = password.getText().toCharArray();
        if (mail.isBlank() || pw.length == 0) {
            AuthLayout.setNote(error, "Enter your email and password.");
            return;
        }
        AuthLayout.setBusy(loginButton, true, BUTTON_TEXT);
        // Password checking is deliberately slow (PBKDF2), so it runs in the background.
        Background.run(() -> {
            try {
                return ctx.users().login(mail, pw);
            } finally {
                java.util.Arrays.fill(pw, '\0');
            }
        }, (User user) -> {
            password.clear();
            nav.loggedIn(user);
        }, e -> {
            AuthLayout.setBusy(loginButton, false, BUTTON_TEXT);
            password.clear();
            AuthLayout.setNote(error, e instanceof ValidationException
                    ? e.getMessage() : "Something went wrong: " + e.getMessage());
            password.requestFocus();
        });
    }
}
