package com.lifeadmin.ui;

import com.lifeadmin.model.RollCheck;
import com.lifeadmin.ocr.DocumentImages;
import com.lifeadmin.service.ScanService;
import com.lifeadmin.service.ScanService.ScanResult;
import com.lifeadmin.service.ScanService.StudentInfo;
import com.lifeadmin.util.Background;
import com.lifeadmin.util.CameraScanner;
import com.lifeadmin.util.QrCodes;
import javafx.embed.swing.SwingFXUtils;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import javafx.stage.FileChooser;
import javafx.stage.Window;

import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Path;
import java.time.format.DateTimeFormatter;

/**
 * The guard's screen: scan a student's QR with the webcam, load a picture of
 * it, or type/scan the code into the box (USB barcode scanners type the code
 * and press Enter). The result shows a big VALID / INVALID with the student's
 * photo and ID card.
 */
public class AuthorityScanView extends ScrollPane {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM yyyy");

    private final AppContext ctx;
    private final ScanService scans;
    private final CameraScanner camera = new CameraScanner();
    private final StackPane cameraBox = new StackPane();
    private final ImageView cameraView = new ImageView();
    private final Button cameraButton = new Button("Start camera", Icons.of(Icons.SCAN, 15));
    private final TextField manual = new TextField();
    private final Label inputError = AuthLayout.note("error", Icons.ALERT);
    private final VBox resultBody = new VBox(14);
    private String lastCode;
    private long lastCodeAt;
    private boolean checking;

    public AuthorityScanView(AppContext ctx, String guardName) {
        this.ctx = ctx;
        this.scans = ctx.scans();

        Label title = new Label("Scan student ID");
        title.getStyleClass().add("page-title");
        title.setId("authority-title");
        Label subtitle = new Label("Logged in as " + guardName);
        subtitle.getStyleClass().add("page-subtitle");

        VBox left = inputCard();
        left.setPrefWidth(480);
        left.setMinWidth(480);
        left.setMaxWidth(480); // keep the camera panel the same size whatever the result shows
        VBox right = resultCard();
        HBox.setHgrow(right, Priority.ALWAYS);
        HBox body = new HBox(14, left, right);

        VBox area = new VBox(16, new VBox(title, subtitle), body);
        area.getStyleClass().add("content-area");
        setContent(area);
        setFitToWidth(true);
        setFitToHeight(true);
        setHbarPolicy(ScrollBarPolicy.NEVER);
        showEmpty();
    }

    // ================================================================== layout

    private VBox inputCard() {
        Label t = new Label("Scan a QR");
        t.getStyleClass().add("section-title");

        Label off = new Label("Camera is off");
        VBox placeholder = new VBox(8, Icons.of(Icons.SCAN, 40), off);
        placeholder.setAlignment(Pos.CENTER);
        placeholder.setId("camera-placeholder");
        cameraView.setPreserveRatio(true);
        cameraView.setFitWidth(440);
        cameraView.setFitHeight(300);
        cameraBox.getChildren().addAll(placeholder, cameraView);
        cameraBox.getStyleClass().add("camera-box");
        cameraBox.setMinHeight(300);
        cameraBox.setPrefHeight(300);
        Rectangle clip = new Rectangle();
        clip.setArcWidth(16);
        clip.setArcHeight(16);
        clip.widthProperty().bind(cameraBox.widthProperty());
        clip.heightProperty().bind(cameraBox.heightProperty());
        cameraBox.setClip(clip);
        // A picture of a QR can also be dropped onto the camera area.
        DropZone.markAsDropTarget(cameraBox);
        DropZone.enableDrop(cameraBox, p -> DocumentImages.canScan(p), this::readImage,
                s -> cameraBox.setOpacity(s == DropZone.DragState.OVER ? 0.7 : 1));

        cameraButton.getStyleClass().add("primary");
        cameraButton.setId("camera-button");
        cameraButton.setOnAction(e -> toggleCamera());
        Button load = new Button("Load QR image", Icons.of(Icons.UPLOAD, 15));
        load.setId("load-qr-image");
        load.setOnAction(e -> chooseImage());
        HBox buttons = new HBox(8, cameraButton, load);

        manual.setId("manual-code");
        manual.setPromptText("Type or scan the code, then press Enter");
        manual.setOnAction(e -> check(manual.getText(), "typed"));
        manual.textProperty().addListener((o, a, b) -> AuthLayout.setNote(inputError, null));
        Button checkButton = new Button("Check");
        checkButton.setId("manual-check");
        checkButton.setOnAction(e -> check(manual.getText(), "typed"));
        HBox.setHgrow(manual, Priority.ALWAYS);
        HBox manualRow = new HBox(8, manual, checkButton);
        Label manualHint = new Label("USB barcode scanners work here too: click the box and scan.");
        manualHint.getStyleClass().addAll("muted", "small");
        manualHint.setWrapText(true);

        VBox card = new VBox(12, t, cameraBox, buttons, AuthLayout.fieldLabel("Or enter the code"), manualRow,
                manualHint, inputError);
        card.getStyleClass().addAll("card", "profile-card");
        card.setMaxHeight(Region.USE_PREF_SIZE);
        return card;
    }

    private VBox resultCard() {
        VBox card = new VBox(resultBody);
        card.getStyleClass().addAll("card", "profile-card");
        card.setMaxHeight(Region.USE_PREF_SIZE);
        card.setMinWidth(380);
        return card;
    }

    // ================================================================== input

    private void toggleCamera() {
        if (camera.isRunning()) {
            stopCamera();
            return;
        }
        cameraButton.setText("Stop camera");
        AuthLayout.setNote(inputError, null);
        camera.start(frame -> cameraView.setImage(SwingFXUtils.toFXImage(frame, null)),
                code -> check(code, "camera"),
                message -> {
                    stopCamera();
                    AuthLayout.setNote(inputError, message);
                });
    }

    private void stopCamera() {
        camera.stop();
        cameraView.setImage(null);
        cameraButton.setText("Start camera");
    }

    private void chooseImage() {
        FileChooser fc = new FileChooser();
        fc.setTitle("Choose a picture of the QR code");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Images and PDFs",
                "*.png", "*.jpg", "*.jpeg", "*.bmp", "*.gif", "*.pdf"));
        File f = fc.showOpenDialog(window());
        if (f != null) {
            readImage(f.toPath());
        }
    }

    /** Finds the QR in a picture (slow thread), then checks it. */
    public void readImage(Path file) {
        AuthLayout.setNote(inputError, null);
        Background.runSlow(() -> QrCodes.decode(DocumentImages.load(file)).orElse(null), code -> {
            if (code == null) {
                AuthLayout.setNote(inputError, "No QR code was found in that picture.");
            } else {
                check(code, "image");
            }
        }, e -> AuthLayout.setNote(inputError, "Couldn't open that picture: " + e.getMessage()));
    }

    /** Checks a code in the background and shows the result. */
    public void check(String code, String source) {
        if (code == null || code.isBlank()) {
            AuthLayout.setNote(inputError, "Enter or scan a code first.");
            return;
        }
        long now = System.currentTimeMillis();
        if (checking || (code.equals(lastCode) && now - lastCodeAt < 4000 && source.equals("camera"))) {
            return; // the camera sees the same QR many times a second; check it once
        }
        lastCode = code;
        lastCodeAt = now;
        checking = true;
        Background.run(() -> scans.verify(code), result -> {
            checking = false;
            manual.clear();
            showResult(result);
        }, e -> {
            checking = false;
            AuthLayout.setNote(inputError, e.getMessage());
        });
    }

    // ================================================================== result

    private void showEmpty() {
        Label t = new Label("Waiting for a scan");
        t.getStyleClass().add("empty-title");
        Label b = new Label("Scan a student's QR to check who they are. You'll see their photo, roll number, "
                + "hostel, mess card and the ID card they uploaded.");
        b.getStyleClass().add("muted");
        b.setWrapText(true);
        b.setStyle("-fx-text-alignment: center;");
        StackPane icon = new StackPane(Icons.of(Icons.SHIELD, 44));
        icon.getStyleClass().add("empty-icon");
        VBox empty = new VBox(10, icon, t, b);
        empty.setAlignment(Pos.CENTER);
        empty.setPadding(new Insets(50, 20, 50, 20));
        resultBody.getChildren().setAll(empty);
    }

    private void showResult(ScanResult r) {
        boolean ok = r.status().ok();
        Label title = new Label(ok ? "VALID" : r.status() == ScanService.Status.EXPIRED ? "EXPIRED" : "INVALID");
        title.getStyleClass().add("result-title");
        title.setId("result-title");
        Label status = new Label(ok ? "Verified LifeAdmin student" : r.status().label());
        Label message = new Label(r.message());
        message.setWrapText(true);
        message.setId("result-message");
        Label when = new Label("Scanned at " + TIME.format(r.scannedAt()));
        when.getStyleClass().add("small");
        VBox text = new VBox(2, title, status, message, when);
        HBox.setHgrow(text, Priority.ALWAYS);
        HBox banner = new HBox(Icons.of(ok ? Icons.CHECK_CIRCLE : Icons.ALERT, 44), text);
        banner.setAlignment(Pos.CENTER_LEFT);
        banner.getStyleClass().addAll("result-banner", ok ? "valid" : "invalid");
        banner.setId("result-banner");

        resultBody.getChildren().setAll(banner);
        if (ok && r.student() != null) {
            resultBody.getChildren().add(studentDetails(r.student()));
        }
    }

    private VBox studentDetails(StudentInfo s) {
        StackPane photo = new StackPane(Icons.of(Icons.USER, 50));
        photo.getStyleClass().add("big-photo");
        photo.setMinSize(112, 112);
        photo.setMaxSize(112, 112);
        if (s.photo() != null) {
            ImageView v = new ImageView(new Image(s.photo().toUri().toString(), 224, 224, true, true, true));
            v.setFitWidth(112);
            v.setFitHeight(112);
            v.setClip(new Circle(56, 56, 56));
            photo.getChildren().setAll(v);
        }
        Label name = new Label(s.fullName() == null || s.fullName().isBlank() ? "(name not filled in)" : s.fullName());
        name.getStyleClass().add("student-name");
        name.setId("result-name");
        name.setWrapText(true);
        VBox facts = new VBox(5, name,
                fact("Roll number", s.rollNumber()),
                fact("Email", s.email()),
                fact("Hostel", s.hostel() == null ? "Not given" : s.hostel()));
        Label mess = new Label(s.messStatus().label()
                + (s.messValidTo() == null ? "" : "  (until " + DATE.format(s.messValidTo()) + ")"));
        mess.getStyleClass().addAll("pill", switch (s.messStatus()) {
            case ACTIVE -> "pill-done";
            case EXPIRED -> "pill-overdue";
            default -> "pill-pending";
        });
        mess.setId("result-mess");
        HBox messRow = new HBox(10, infoKey("Mess card"), mess);
        messRow.setAlignment(Pos.CENTER_LEFT);
        facts.getChildren().add(messRow);
        HBox top = new HBox(18, photo, facts);
        top.setAlignment(Pos.CENTER_LEFT);

        VBox box = new VBox(12, top);
        if (s.rollCheck() == RollCheck.MISMATCH) {
            Label warn = AuthLayout.note("warn", Icons.ALERT);
            AuthLayout.setNote(warn, "The roll number on the uploaded ID card didn't match this account. Check the physical card.");
            warn.setId("result-roll-warning");
            VBox.setMargin(warn, Insets.EMPTY);
            box.getChildren().add(warn);
        }

        Label cardTitle = new Label("Uploaded ID card");
        cardTitle.getStyleClass().add("section-title");
        StackPane card = new StackPane(Icons.of(Icons.ID_CARD, 34));
        card.getStyleClass().add("id-thumb");
        card.setMinSize(320, 200);
        card.setMaxSize(320, 200);
        card.setOnMouseClicked(e -> ctx.host().showDocument(s.idCard().toUri().toString()));
        Tooltip.install(card, new Tooltip("Open full size"));
        Background.runSlow(() -> SwingFXUtils.toFXImage(scale(DocumentImages.load(s.idCard()), 640), null), img -> {
            ImageView v = new ImageView(img);
            v.setFitWidth(320);
            v.setFitHeight(200);
            v.setPreserveRatio(true);
            card.getChildren().setAll(v);
        }, e -> { });
        box.getChildren().addAll(cardTitle, card);
        return box;
    }

    private static HBox fact(String key, String value) {
        Label v = new Label(value);
        v.setWrapText(true);
        HBox row = new HBox(10, infoKey(key), v);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    private static Label infoKey(String key) {
        Label k = new Label(key);
        k.getStyleClass().add("info-key");
        k.setMinWidth(86);
        return k;
    }

    private static BufferedImage scale(BufferedImage src, int width) {
        if (src.getWidth() <= width) {
            return src;
        }
        int h = (int) Math.round(src.getHeight() * (width / (double) src.getWidth()));
        BufferedImage out = new BufferedImage(width, h, BufferedImage.TYPE_INT_RGB);
        var g = out.createGraphics();
        g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(src, 0, 0, width, h, null);
        g.dispose();
        return out;
    }

    /** Turns the camera off when leaving this screen. */
    public void dispose() {
        camera.stop();
    }

    private Window window() {
        return getScene() == null ? null : getScene().getWindow();
    }
}
