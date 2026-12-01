package com.lifeadmin.ui;

import com.lifeadmin.model.RollCheck;
import com.lifeadmin.model.StudentProfile;
import com.lifeadmin.model.User;
import com.lifeadmin.ocr.DocumentImages;
import com.lifeadmin.service.ProfileService;
import com.lifeadmin.service.ValidationException;
import com.lifeadmin.util.Background;
import javafx.animation.PauseTransition;
import javafx.embed.swing.SwingFXUtils;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import javafx.stage.FileChooser;
import javafx.stage.Window;
import javafx.util.Duration;

import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Path;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * "My profile": name, hostel, mess card dates and photo on the left; the
 * college ID card and the QR lock on the right. All loading and saving runs
 * in the background.
 */
public class ProfileView extends ScrollPane {

    private static final DateTimeFormatter UPLOADED = DateTimeFormatter.ofPattern("d MMM yyyy");
    private static final Predicate<Path> ID_TYPES = p -> hasExtension(p, ".png", ".jpg", ".jpeg", ".pdf");
    private static final Predicate<Path> PHOTO_TYPES = p -> hasExtension(p, ".png", ".jpg", ".jpeg");

    private final AppContext ctx;
    private final ProfileService profiles;
    private final User user;
    private final Consumer<StudentProfile> onChanged;
    private final Runnable onGenerateQr;

    // left card
    private final StackPane photo = new StackPane();
    private final TextField fullName = new TextField();
    private final ComboBox<String> hostel = new ComboBox<>();
    private final DatePicker messFrom = new DatePicker();
    private final DatePicker messTo = new DatePicker();
    private final Label messPill = new Label();
    private final Label saveError = AuthLayout.note("error", Icons.ALERT);
    private final Label saved = AuthLayout.note("success", Icons.CHECK_CIRCLE);
    private final Button saveButton = new Button("Save changes");

    // ID card
    private final Label idPill = new Label();
    private final VBox idBody = new VBox(10);
    private final DropZone idDrop;
    private final Label idError = AuthLayout.note("error", Icons.ALERT);

    // QR
    private final VBox qrBody = new VBox(8);

    private StudentProfile current;

    public ProfileView(AppContext ctx, User user, Consumer<StudentProfile> onChanged, Runnable onGenerateQr) {
        this.ctx = ctx;
        this.profiles = ctx.profiles();
        this.user = user;
        this.onChanged = onChanged;
        this.onGenerateQr = onGenerateQr;
        idDrop = new DropZone(true, "Drop a photo or scan of your ID card", "PNG, JPG or PDF · up to 5 MB",
                ID_TYPES, "Use a PNG, JPG or PDF file", this::uploadIdCard,
                new FileChooser.ExtensionFilter("ID card (PNG, JPG, PDF)", "*.png", "*.jpg", "*.jpeg", "*.pdf"));
        idDrop.setId("id-card-drop");
        idDrop.setMinHeight(150);

        Label title = new Label("My profile");
        title.getStyleClass().add("page-title");
        Label subtitle = new Label("Shown to a guard only when they scan your QR");
        subtitle.getStyleClass().add("page-subtitle");
        saveButton.getStyleClass().add("primary");
        saveButton.setId("profile-save");
        saveButton.setOnAction(e -> saveDetails());
        Region grow = new Region();
        HBox.setHgrow(grow, Priority.ALWAYS);
        HBox header = new HBox(10, new VBox(title, subtitle), grow, saved, saveButton);
        header.setAlignment(Pos.BOTTOM_LEFT);
        saved.setMaxWidth(Region.USE_PREF_SIZE);
        VBox.setMargin(saved, Insets.EMPTY);

        VBox left = detailsCard();
        HBox.setHgrow(left, Priority.ALWAYS);
        VBox right = new VBox(14, idCardCard(), qrCard());
        right.setPrefWidth(380);
        right.setMinWidth(340);
        HBox body = new HBox(14, left, right);

        VBox area = new VBox(16, header, body);
        area.getStyleClass().add("content-area");
        setContent(area);
        setFitToWidth(true);
        setFitToHeight(true);
        setHbarPolicy(ScrollBarPolicy.NEVER);
        getStyleClass().add("profile-scroll");

        load();
    }

    // ================================================================== layout

    private VBox detailsCard() {
        photo.getStyleClass().add("photo-circle");
        photo.setMinSize(76, 76);
        photo.setMaxSize(76, 76);
        photo.setOnMouseClicked(e -> choosePhoto());
        Tooltip.install(photo, new Tooltip("Click or drop a photo here"));
        DropZone.markAsDropTarget(photo);
        DropZone.enableDrop(photo, PHOTO_TYPES, this::uploadPhoto, s -> photo.setOpacity(s == DropZone.DragState.OVER ? 0.6 : 1));
        Label photoTitle = new Label("Profile photo");
        photoTitle.getStyleClass().add("section-title");
        Label photoHint = new Label("A clear photo of your face (PNG or JPG)");
        photoHint.getStyleClass().addAll("muted", "small");
        Button choose = new Button("Choose photo", Icons.of(Icons.UPLOAD, 14));
        choose.setOnAction(e -> choosePhoto());
        VBox photoText = new VBox(3, photoTitle, photoHint, choose);
        HBox photoRow = new HBox(16, photo, photoText);
        photoRow.setAlignment(Pos.CENTER_LEFT);
        VBox.setMargin(photoRow, new Insets(0, 0, 6, 0));

        fullName.setId("profile-name");
        fullName.setPromptText("As on your ID card");
        TextField roll = new TextField(user.getRollNumber());
        roll.setEditable(false);
        roll.setFocusTraversable(false);
        roll.getStyleClass().add("read-only");
        roll.setTooltip(new Tooltip("Your roll number comes from sign-up and can't be changed"));
        hostel.setEditable(true);
        hostel.getItems().setAll(ctx.hostels());
        hostel.setMaxWidth(Double.MAX_VALUE);
        hostel.setId("profile-hostel");
        messFrom.setPromptText("From");
        messTo.setPromptText("To");
        messFrom.setMaxWidth(Double.MAX_VALUE);
        messTo.setMaxWidth(Double.MAX_VALUE);
        messFrom.valueProperty().addListener((o, a, b) -> updateMessPill());
        messTo.valueProperty().addListener((o, a, b) -> updateMessPill());

        GridPane grid = new GridPane();
        grid.setHgap(12);
        ColumnConstraints half = new ColumnConstraints();
        half.setPercentWidth(50);
        grid.getColumnConstraints().addAll(half, half);
        grid.add(field("Roll number", roll), 0, 0);
        grid.add(field("Hostel", hostel), 1, 0);
        Label messLabel = AuthLayout.fieldLabel("Mess card valid");
        messPill.getStyleClass().add("pill");
        HBox messHeader = new HBox(8, messLabel, messPill);
        messHeader.setAlignment(Pos.BOTTOM_LEFT);
        GridPane dates = new GridPane();
        dates.setHgap(12);
        dates.getColumnConstraints().addAll(half, half);
        dates.add(messFrom, 0, 0);
        dates.add(messTo, 1, 0);

        VBox card = new VBox(photoRow, AuthLayout.fieldLabel("Full name"), fullName, grid, messHeader, dates, saveError);
        card.getStyleClass().addAll("card", "profile-card");
        card.setMaxHeight(Region.USE_PREF_SIZE);
        fullName.textProperty().addListener((o, a, b) -> AuthLayout.setNote(saveError, null));
        return card;
    }

    private VBox idCardCard() {
        Label t = new Label("College ID card");
        t.getStyleClass().add("section-title");
        idPill.getStyleClass().add("pill");
        Region grow = new Region();
        HBox.setHgrow(grow, Priority.ALWAYS);
        HBox head = new HBox(8, t, grow, idPill);
        head.setAlignment(Pos.CENTER_LEFT);
        VBox card = new VBox(10, head, idBody, idError);
        card.getStyleClass().addAll("card", "profile-card");
        VBox.setMargin(idError, Insets.EMPTY);
        return card;
    }

    private VBox qrCard() {
        Label t = new Label("My campus QR");
        t.getStyleClass().add("section-title");
        VBox card = new VBox(8, t, qrBody);
        card.getStyleClass().addAll("card", "profile-card");
        return card;
    }

    private static VBox field(String label, Node control) {
        return new VBox(AuthLayout.fieldLabel(label), control);
    }

    // ================================================================== showing data

    private void load() {
        Background.run(profiles::myProfile, this::show, e -> AuthLayout.setNote(saveError, message(e)));
    }

    private void show(StudentProfile p) {
        current = p;
        fullName.setText(p.getFullName() == null ? "" : p.getFullName());
        hostel.setValue(p.getHostel());
        messFrom.setValue(p.getMessValidFrom());
        messTo.setValue(p.getMessValidTo());
        updateMessPill();
        showPhoto(p.getPhotoPath());
        showIdCard(p);
        showQr(p);
    }

    private void updateMessPill() {
        StudentProfile tmp = new StudentProfile();
        tmp.setMessValidFrom(messFrom.getValue());
        tmp.setMessValidTo(messTo.getValue());
        StudentProfile.MessStatus s = tmp.messStatus(profiles.today());
        messPill.setText(s.label());
        messPill.getStyleClass().removeAll("pill-done", "pill-overdue", "pill-pending");
        messPill.getStyleClass().add(switch (s) {
            case ACTIVE -> "pill-done";
            case EXPIRED -> "pill-overdue";
            default -> "pill-pending";
        });
    }

    private void showPhoto(Path path) {
        if (path == null) {
            photo.getChildren().setAll(Icons.of(Icons.USER, 34));
            return;
        }
        ImageView view = new ImageView(new Image(path.toUri().toString(), 152, 152, true, true, true));
        view.setFitWidth(76);
        view.setFitHeight(76);
        view.setPreserveRatio(false);
        view.setClip(new Circle(38, 38, 38));
        photo.getChildren().setAll(view);
    }

    private void showIdCard(StudentProfile p) {
        idPill.getStyleClass().removeAll("pill-soon", "pill-done");
        if (!p.hasIdCard()) {
            idPill.setText("Required");
            idPill.getStyleClass().add("pill-soon");
            idDrop.reset();
            idBody.getChildren().setAll(idDrop);
            return;
        }
        idPill.setText("Uploaded");
        idPill.getStyleClass().add("pill-done");

        StackPane thumb = new StackPane(Icons.of(Icons.ID_CARD, 30));
        thumb.getStyleClass().add("id-thumb");
        thumb.setMinSize(120, 76);
        thumb.setMaxSize(120, 76);
        thumb.setOnMouseClicked(e -> openIdCard());
        Tooltip.install(thumb, new Tooltip("Open"));
        loadThumbnail(p.getIdCardPath(), thumb);

        Label name = new Label(p.getIdCardName());
        name.getStyleClass().add("section-title");
        name.setMinWidth(0);
        Label meta = new Label("Uploaded " + UPLOADED.format(p.getIdCardUploadedAt()) + " · " + size(p.getIdCardSize()));
        meta.getStyleClass().addAll("muted", "small");
        VBox text = new VBox(2, name, meta);
        text.setMinWidth(0);
        HBox row = new HBox(12, thumb, text);
        row.setAlignment(Pos.CENTER_LEFT);

        Label check = rollCheckNote(p.getIdCardRollCheck());

        Button open = new Button("Open", Icons.of(Icons.OPEN, 14));
        open.setOnAction(e -> openIdCard());
        Button replace = new Button("Replace", Icons.of(Icons.UPLOAD, 14));
        replace.setOnAction(e -> browseIdCard());
        Button remove = new Button("Remove", Icons.of(Icons.TRASH, 14));
        remove.setId("id-card-remove");
        remove.getStyleClass().add("danger");
        remove.setOnAction(e -> removeIdCard());
        HBox buttons = new HBox(6, open, replace, remove);
        buttons.getChildren().forEach(b -> {
            HBox.setHgrow(b, Priority.ALWAYS);
            ((Button) b).setMaxWidth(Double.MAX_VALUE);
        });

        VBox uploaded = new VBox(10, row, check, buttons);
        uploaded.setId("id-card-uploaded");
        // You can also drop a new card straight onto it to replace it.
        DropZone.markAsDropTarget(uploaded);
        DropZone.enableDrop(uploaded, ID_TYPES, this::uploadIdCard,
                s -> uploaded.setOpacity(s == DropZone.DragState.OVER ? 0.6 : 1));
        idBody.getChildren().setAll(uploaded);
    }

    private Label rollCheckNote(RollCheck check) {
        Label note;
        if (check == null) {
            note = AuthLayout.note("info", Icons.SEARCH);
            ProgressIndicator spin = new ProgressIndicator();
            spin.setPrefSize(14, 14);
            note.setGraphic(spin);
            AuthLayout.setNote(note, "Reading the roll number on your card...");
        } else if (check == RollCheck.MATCH) {
            note = AuthLayout.note("success", Icons.CHECK_CIRCLE);
            AuthLayout.setNote(note, "Roll number on card matches " + user.getRollNumber());
        } else if (check == RollCheck.MISMATCH) {
            note = AuthLayout.note("warn", Icons.ALERT);
            AuthLayout.setNote(note, "The roll number on this card doesn't match " + user.getRollNumber()
                    + ". Guards will see a warning when they scan you.");
        } else {
            note = AuthLayout.note("info", Icons.ALERT);
            AuthLayout.setNote(note, "Couldn't read a roll number on the card. That's fine; guards will check it by eye.");
        }
        note.setId("roll-check-note");
        VBox.setMargin(note, Insets.EMPTY);
        return note;
    }

    private void showQr(StudentProfile p) {
        if (!p.hasIdCard()) {
            Label locked = AuthLayout.note("info", Icons.LOCK);
            AuthLayout.setNote(locked, "Upload your college ID card first. Guards check it against you when they scan your QR.");
            VBox.setMargin(locked, Insets.EMPTY);
            Button disabled = new Button("Generate my QR", Icons.of(Icons.QR, 15));
            disabled.getStyleClass().addAll("primary", "wide");
            disabled.setMaxWidth(Double.MAX_VALUE);
            disabled.setDisable(true);
            disabled.setId("generate-qr");
            qrBody.getChildren().setAll(locked, disabled);
        } else {
            Label ready = new Label("Ready. Your QR changes every 2 minutes, so a screenshot can't be reused.");
            ready.getStyleClass().add("muted");
            ready.setWrapText(true);
            Button generate = new Button("Generate my QR", Icons.of(Icons.QR, 15));
            generate.getStyleClass().addAll("primary", "wide");
            generate.setMaxWidth(Double.MAX_VALUE);
            generate.setId("generate-qr");
            generate.setOnAction(e -> onGenerateQr.run());
            qrBody.getChildren().setAll(ready, generate);
        }
    }

    // ================================================================== actions

    private void saveDetails() {
        String name = fullName.getText();
        String hall = hostel.getEditor().getText();
        var from = messFrom.getValue();
        var to = messTo.getValue();
        AuthLayout.setBusy(saveButton, true, "Save changes");
        Background.run(() -> profiles.saveDetails(name, hall, from, to), p -> {
            AuthLayout.setBusy(saveButton, false, "Save changes");
            current = p;
            AuthLayout.setNote(saved, "Saved");
            PauseTransition hide = new PauseTransition(Duration.seconds(3));
            hide.setOnFinished(e -> AuthLayout.setNote(saved, null));
            hide.play();
            onChanged.accept(p);
        }, e -> {
            AuthLayout.setBusy(saveButton, false, "Save changes");
            AuthLayout.setNote(saveError, message(e));
        });
    }

    private void choosePhoto() {
        FileChooser fc = new FileChooser();
        fc.setTitle("Choose a profile photo");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Photo (PNG, JPG)", "*.png", "*.jpg", "*.jpeg"));
        File f = fc.showOpenDialog(window());
        if (f != null) {
            uploadPhoto(f.toPath());
        }
    }

    private void uploadPhoto(Path file) {
        Background.run(() -> profiles.uploadPhoto(file), p -> {
            current = p;
            showPhoto(p.getPhotoPath());
            AuthLayout.setNote(saveError, null);
        }, e -> AuthLayout.setNote(saveError, message(e)));
    }

    private void browseIdCard() {
        FileChooser fc = new FileChooser();
        fc.setTitle("Choose your college ID card");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("ID card (PNG, JPG, PDF)",
                "*.png", "*.jpg", "*.jpeg", "*.pdf"));
        File f = fc.showOpenDialog(window());
        if (f != null) {
            uploadIdCard(f.toPath());
        }
    }

    /** Saves the card, then reads the roll number with OCR on the slow thread. */
    private void uploadIdCard(Path file) {
        AuthLayout.setNote(idError, null);
        Background.run(() -> profiles.uploadIdCard(file), p -> {
            current = p;
            showIdCard(p);
            showQr(p);
            onChanged.accept(p);
            Path card = p.getIdCardPath();
            Background.runSlow(() -> profiles.readRollNumber(card),
                    result -> Background.run(() -> profiles.saveRollCheck(card, result), updated -> {
                        if (current != null && card.equals(current.getIdCardPath())) {
                            current = updated;
                            showIdCard(updated);
                        }
                    }, e -> { }),
                    e -> { });
        }, e -> {
            idDrop.reset();
            AuthLayout.setNote(idError, message(e));
        });
    }

    private void removeIdCard() {
        if (!Alerts.confirm(window(), "Remove your ID card?",
                "Your QR will be locked until you upload a card again.")) {
            return;
        }
        Background.run(profiles::removeIdCard, p -> {
            current = p;
            showIdCard(p);
            showQr(p);
            onChanged.accept(p);
        }, e -> AuthLayout.setNote(idError, message(e)));
    }

    private void openIdCard() {
        if (current != null && current.hasIdCard()) {
            ctx.host().showDocument(current.getIdCardPath().toUri().toString());
        }
    }

    private void loadThumbnail(Path card, StackPane box) {
        Background.runSlow(() -> {
            BufferedImage img = DocumentImages.load(card);
            return SwingFXUtils.toFXImage(scale(img, 240), null);
        }, image -> {
            ImageView view = new ImageView(image);
            view.setFitWidth(120);
            view.setFitHeight(76);
            view.setPreserveRatio(true);
            Rectangle clip = new Rectangle(120, 76);
            clip.setArcWidth(12);
            clip.setArcHeight(12);
            box.setClip(clip);
            box.getChildren().setAll(view);
        }, e -> { /* keep the ID card icon */ });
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

    // ================================================================== helpers

    private static String size(long bytes) {
        return bytes >= 1024 * 1024
                ? String.format(Locale.ROOT, "%.1f MB", bytes / 1024.0 / 1024.0)
                : Math.max(1, bytes / 1024) + " KB";
    }

    private static boolean hasExtension(Path p, String... exts) {
        String n = p.getFileName().toString().toLowerCase(Locale.ROOT);
        for (String e : exts) {
            if (n.endsWith(e)) {
                return true;
            }
        }
        return false;
    }

    private static String message(Throwable e) {
        return e instanceof ValidationException ? e.getMessage() : "Something went wrong: " + e.getMessage();
    }

    private Window window() {
        return getScene() == null ? null : getScene().getWindow();
    }
}
