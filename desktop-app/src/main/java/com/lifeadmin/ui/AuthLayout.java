package com.lifeadmin.ui;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * The two-panel layout shared by the login and sign-up screens: a calm
 * brand panel on the left and the form on the right. Also holds small
 * helpers for form notes and busy buttons.
 */
public final class AuthLayout {

    private AuthLayout() {
    }

    /** Builds the whole screen around {@code form}. */
    public static BorderPane wrap(Node form) {
        Label title = new Label("LifeAdmin");
        title.getStyleClass().add("auth-brand-title");
        HBox brand = new HBox(12, Icons.logo(36), title);
        brand.setAlignment(Pos.CENTER_LEFT);
        Label text = new Label("Your deadlines, documents and campus ID in one place.");
        text.getStyleClass().add("auth-brand-text");
        text.setWrapText(true);
        VBox features = new VBox(12,
                feature(Icons.LIST, "Track chores and renewals"),
                feature(Icons.FILE, "Keep documents private"),
                feature(Icons.QR, "Show your campus ID as a QR"),
                feature(Icons.SHIELD, "Guards verify you in seconds"));
        VBox.setMargin(features, new Insets(10, 0, 0, 0));
        VBox left = new VBox(brand, text, features);
        left.getStyleClass().add("auth-brand");
        left.setPrefWidth(330);
        left.setMinWidth(300);

        StackPane right = new StackPane(form);
        right.getStyleClass().add("auth-panel");
        right.setAlignment(Pos.CENTER);
        right.setPadding(new Insets(30));

        BorderPane root = new BorderPane();
        root.setLeft(left);
        root.setCenter(right);
        return root;
    }

    private static Label feature(String icon, String text) {
        Label l = new Label(text, Icons.of(icon, 17));
        l.getStyleClass().add("auth-feature");
        l.setGraphicTextGap(10);
        return l;
    }

    /** A label above a field. */
    public static Label fieldLabel(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("form-label");
        VBox.setMargin(l, new Insets(10, 0, 2, 0));
        return l;
    }

    /** A coloured message box (error / success / dev) that is hidden while empty. */
    public static Label note(String kind, String iconPath) {
        Label l = new Label();
        l.getStyleClass().addAll("note", kind);
        l.setGraphic(Icons.of(iconPath, 15));
        l.setMaxWidth(Double.MAX_VALUE);
        VBox.setMargin(l, new Insets(10, 0, 0, 0));
        setNote(l, null);
        return l;
    }

    public static void setNote(Label note, String text) {
        boolean show = text != null && !text.isBlank();
        note.setText(show ? text : "");
        note.setVisible(show);
        note.setManaged(show);
    }

    /** Shows a small spinner on the button and disables it while work runs. */
    public static void setBusy(Button button, boolean busy, String idleText) {
        if (busy) {
            ProgressIndicator spin = new ProgressIndicator();
            spin.setPrefSize(14, 14);
            spin.setMaxSize(14, 14);
            button.setGraphic(spin);
            button.setText("Please wait...");
        } else {
            button.setGraphic(null);
            button.setText(idleText);
        }
        button.setDisable(busy);
    }

    /** A full-width primary button. */
    public static Button primary(String text) {
        Button b = new Button(text);
        b.getStyleClass().add("primary");
        b.setMaxWidth(Double.MAX_VALUE);
        b.setPadding(new Insets(8, 14, 8, 14));
        VBox.setMargin(b, new Insets(16, 0, 0, 0));
        return b;
    }

    /**
     * A password box with an eye button to show or hide what was typed.
     * Returns the stack; read the password from {@code field}.
     */
    public static StackPane passwordWithEye(PasswordField field) {
        TextField visible = new TextField();
        visible.textProperty().bindBidirectional(field.textProperty());
        visible.setVisible(false);
        visible.setManaged(false);
        visible.setPromptText(field.getPromptText());
        Button eye = new Button(null, Icons.of(Icons.EYE, 16));
        eye.getStyleClass().setAll("eye-button");
        eye.setFocusTraversable(false);
        eye.setOnAction(e -> {
            boolean show = !visible.isVisible();
            visible.setVisible(show);
            visible.setManaged(show);
            field.setVisible(!show);
            field.setManaged(!show);
            eye.setGraphic(Icons.of(show ? Icons.EYE_OFF : Icons.EYE, 16));
            (show ? visible : field).requestFocus();
            (show ? visible : field).end();
        });
        field.setPadding(new Insets(6, 40, 6, 10));
        visible.setPadding(new Insets(6, 40, 6, 10));
        StackPane box = new StackPane(field, visible, eye);
        StackPane.setAlignment(eye, Pos.CENTER_RIGHT);
        StackPane.setMargin(eye, new Insets(0, 4, 0, 0));
        return box;
    }
}
