package com.lifeadmin.ui;

import com.lifeadmin.model.User;
import com.lifeadmin.service.QrService;
import com.lifeadmin.service.QrService.IssuedQr;
import com.lifeadmin.util.Background;
import com.lifeadmin.util.QrCodes;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Window;
import javafx.util.Duration;

import java.time.LocalDateTime;

/**
 * Shows the student's campus QR with a countdown. When it runs out a new one
 * is made automatically; "New QR" makes one straight away. The QR holds only
 * a random token, so a screenshot stops working after two minutes.
 */
public class QrDialog extends Dialog<Void> {

    private static final int QR_SIZE = 280;

    private final QrService qr;
    private final StackPane qrBox = new StackPane();
    private final Label countdown = new Label();
    private final ProgressBar timeLeft = new ProgressBar(1);
    private final Label error = AuthLayout.note("error", Icons.ALERT);
    private final Button newQr = new Button("New QR", Icons.of(Icons.REPEAT, 14));
    private final Timeline ticker = new Timeline(new KeyFrame(Duration.millis(500), e -> tick()));
    private IssuedQr current;
    private boolean generating;

    public QrDialog(Window owner, QrService qr, User student, String fullName) {
        this.qr = qr;
        initOwner(owner);
        Styles.apply(this);
        setTitle("My campus QR");
        setHeaderText("My campus QR");

        qrBox.setMinSize(QR_SIZE + 24, QR_SIZE + 24);
        qrBox.setMaxSize(QR_SIZE + 24, QR_SIZE + 24);
        qrBox.setStyle("-fx-background-color: white; -fx-background-radius: 12; -fx-border-color: -border; -fx-border-radius: 12;");
        qrBox.setId("qr-box");

        Label who = new Label(fullName == null || fullName.isBlank() ? student.getEmail() : fullName);
        who.getStyleClass().add("section-title");
        Label roll = new Label("Roll number " + student.getRollNumber());
        roll.getStyleClass().add("muted");
        Label hint = new Label("Show this to the guard. It changes every " + qrLifetimeText() + ", so a screenshot can't be reused.");
        hint.getStyleClass().addAll("muted", "small");
        hint.setWrapText(true);
        hint.setMaxWidth(QR_SIZE + 24);
        hint.setStyle("-fx-text-alignment: center;");

        countdown.setId("qr-countdown");
        timeLeft.setMaxWidth(QR_SIZE + 24);
        timeLeft.setPrefHeight(6);
        newQr.setId("qr-new");
        newQr.setOnAction(e -> generate());

        VBox content = new VBox(10, qrBox, who, roll, timeLeft, countdown, newQr, error, hint);
        content.setAlignment(Pos.CENTER);
        content.setPadding(new Insets(4, 20, 4, 20));
        getDialogPane().setContent(content);
        getDialogPane().getButtonTypes().add(new ButtonType("Close", javafx.scene.control.ButtonBar.ButtonData.CANCEL_CLOSE));

        ticker.setCycleCount(Timeline.INDEFINITE);
        setOnShown(e -> generate());
        setOnHidden(e -> ticker.stop());
    }

    private String qrLifetimeText() {
        return "2 minutes";
    }

    /** Asks for a new token in the background and draws it. */
    private void generate() {
        if (generating) {
            return;
        }
        generating = true;
        newQr.setDisable(true);
        ProgressIndicator spin = new ProgressIndicator();
        spin.setMaxSize(40, 40);
        qrBox.getChildren().setAll(spin);
        Background.run(qr::generateMyQr, issued -> {
            generating = false;
            newQr.setDisable(false);
            AuthLayout.setNote(error, null);
            current = issued;
            ImageView view = new ImageView(QrCodes.toFxImage(QrCodes.encode(issued.payload(), QR_SIZE)));
            view.setUserData(issued.payload()); // lets tests read what is shown
            view.setId("qr-image");
            qrBox.getChildren().setAll(view);
            tick();
            ticker.playFromStart();
        }, e -> {
            generating = false;
            newQr.setDisable(false);
            ticker.stop();
            qrBox.getChildren().setAll(Icons.of(Icons.LOCK, 48));
            AuthLayout.setNote(error, e.getMessage());
        });
    }

    private void tick() {
        if (current == null) {
            return;
        }
        long total = current.lifetime().toMillis();
        long left = java.time.Duration.between(LocalDateTime.now(), current.expiresAt()).toMillis();
        if (left <= 0) {
            countdown.setText("Making a new QR...");
            timeLeft.setProgress(0);
            ticker.stop();
            generate(); // keep a working code on screen
            return;
        }
        long secs = (left + 999) / 1000;
        countdown.setText(String.format("Expires in %d:%02d", secs / 60, secs % 60));
        timeLeft.setProgress(left / (double) total);
    }
}
