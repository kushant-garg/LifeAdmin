package com.lifeadmin.ui;

import com.lifeadmin.model.Chore;
import com.lifeadmin.model.DocumentType;
import com.lifeadmin.model.Recurrence;
import com.lifeadmin.ocr.DocumentImages;
import com.lifeadmin.ocr.OcrException;
import com.lifeadmin.service.DateCandidate;
import com.lifeadmin.service.DocumentService;
import com.lifeadmin.service.DocumentService.ScanResult;
import javafx.concurrent.Task;
import javafx.embed.swing.SwingFXUtils;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.stage.FileChooser;
import javafx.stage.Window;

import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.time.LocalDate;

/**
 * Upload a document (drag it in or browse), drag a box around the date, and
 * let OCR fill in the chore. Every field stays editable, so a misread date can
 * be corrected, and the date can be typed by hand if OCR is unavailable.
 */
public class ScanDocumentDialog extends Dialog<ScanDocumentDialog.Request> {

    /** What the user confirmed: the chore to create from the document. */
    public record Request(Path file, DocumentType type, String title, LocalDate documentDate,
                          Recurrence recurrence, String ocrText) {
    }

    private static final double PREVIEW_WIDTH = 520;

    private final DocumentService documents;

    private final DropZone dropZone;
    private final ComboBox<DocumentType> typeBox = new ComboBox<>();
    private final ImageView preview = new ImageView();
    private final Rectangle selection = new Rectangle();
    private final Pane imagePane = new Pane(preview, selection);
    private final StackPane previewArea = new StackPane();
    private final Button scanButton = new Button("Scan whole page");
    private final ProgressIndicator progress = new ProgressIndicator();
    private final TextArea ocrText = new TextArea();
    private final ListView<DateCandidate> candidates = new ListView<>();
    private final TextField title = new TextField();
    private final DatePicker documentDate = new DatePicker();
    private final ComboBox<Recurrence> recurrence = new ComboBox<>();
    private final Label dueHint = new Label();

    private Path file;
    private BufferedImage image;
    private double dragStartX;
    private double dragStartY;

    /** @param initialFile a document to load straight away (e.g. dropped on the main window), or null */
    public ScanDocumentDialog(Window owner, DocumentService documents, Path initialFile) {
        this.documents = documents;
        initOwner(owner);
        Styles.apply(this);
        setTitle("Scan a document");
        setHeaderText("Scan a document");
        setResizable(true);

        dropZone = new DropZone(true, "Drag your document here", "Image or PDF, like a birth certificate or bill",
                DocumentImages::canScan, "Only images and PDFs can be scanned", this::loadFile,
                new FileChooser.ExtensionFilter("Images and PDFs",
                        "*.png", "*.jpg", "*.jpeg", "*.bmp", "*.gif", "*.tif", "*.tiff", "*.pdf"));
        dropZone.setMinHeight(140);

        HBox content = new HBox(20, buildPreview(), buildSteps());
        content.setPadding(new Insets(4, 0, 4, 0));
        getDialogPane().setContent(content);
        applyTypeDefaults(typeBox.getValue());

        ButtonType create = new ButtonType("Create chore", ButtonBar.ButtonData.OK_DONE);
        getDialogPane().getButtonTypes().addAll(create, ButtonType.CANCEL);
        Button createButton = (Button) getDialogPane().lookupButton(create);
        createButton.addEventFilter(ActionEvent.ACTION, e -> {
            if (file == null) {
                e.consume();
                Alerts.warn(window(), "No document yet", "Drag a document in, or use Browse, first.");
            } else if (title.getText().isBlank() || documentDate.getValue() == null) {
                e.consume();
                Alerts.warn(window(), "Missing details",
                        "Enter a title and the date from the document. Scan it, or type it in yourself.");
            }
        });
        setResultConverter(button -> {
            if (button != create) {
                return null;
            }
            // The caller creates the chore in the background (no database work on the JavaFX thread).
            return new Request(file, typeBox.getValue(), title.getText().trim(),
                    documentDate.getValue(), recurrence.getValue(), ocrText.getText());
        });

        if (initialFile != null) {
            setOnShown(e -> loadFile(initialFile));
        }
    }

    // ------------------------------------------------------------ left: preview with selection box

    private Node buildPreview() {
        selection.setFill(Color.web("#3d6a99", 0.14));
        selection.setStroke(Color.web("#3d6a99"));
        selection.setStrokeWidth(2);
        selection.getStrokeDashArray().setAll(6.0, 4.0);
        selection.setManaged(false);
        selection.setVisible(false);
        preview.setPreserveRatio(true);
        preview.setFitWidth(PREVIEW_WIDTH);
        imagePane.setOnMousePressed(e -> {
            if (image == null) {
                return;
            }
            dragStartX = clampX(e.getX());
            dragStartY = clampY(e.getY());
            selection.setX(dragStartX);
            selection.setY(dragStartY);
            selection.setWidth(0);
            selection.setHeight(0);
            selection.setVisible(true);
        });
        imagePane.setOnMouseDragged(e -> {
            if (image == null) {
                return;
            }
            double x = clampX(e.getX());
            double y = clampY(e.getY());
            selection.setX(Math.min(x, dragStartX));
            selection.setY(Math.min(y, dragStartY));
            selection.setWidth(Math.abs(x - dragStartX));
            selection.setHeight(Math.abs(y - dragStartY));
        });
        imagePane.setOnMouseReleased(e -> updateScanButtonText());
        imagePane.setStyle("-fx-cursor: crosshair;");

        ScrollPane scroll = new ScrollPane(imagePane);
        scroll.setPannable(false);
        scroll.setVisible(false);

        StackPane placeholderIcon = new StackPane(Icons.of(Icons.FILE, 44));
        placeholderIcon.getStyleClass().add("empty-icon");
        Label placeholderText = new Label("Your document will appear here");
        placeholderText.getStyleClass().add("muted");
        VBox placeholder = new VBox(10, placeholderIcon, placeholderText);
        placeholder.setAlignment(Pos.CENTER);
        placeholder.setMouseTransparent(true);

        previewArea.getChildren().addAll(placeholder, scroll);
        previewArea.getStyleClass().add("scan-preview");
        previewArea.setPadding(new Insets(8));
        previewArea.setPrefSize(PREVIEW_WIDTH + 26, 560);
        // The preview area also accepts a dropped document.
        DropZone.markAsDropTarget(previewArea);
        DropZone.enableDrop(previewArea, DocumentImages::canScan, this::loadFile, state -> { });

        Label hint = new Label("Tip: drag a box around the date (like \"Date of Birth\") for the best result.");
        hint.getStyleClass().addAll("region-hint", "small");
        hint.setWrapText(true);
        hint.setMaxWidth(PREVIEW_WIDTH);
        return new VBox(8, previewArea, hint);
    }

    // ------------------------------------------------------------ right: the three steps

    private Node buildSteps() {
        typeBox.getItems().setAll(DocumentType.values());
        typeBox.setValue(DocumentType.BIRTH_CERTIFICATE);
        typeBox.setMaxWidth(Double.MAX_VALUE);
        typeBox.valueProperty().addListener((obs, old, t) -> applyTypeDefaults(t));

        Button wholePage = new Button("Clear box");
        wholePage.setTooltip(new javafx.scene.control.Tooltip("Remove the box and scan the whole page"));
        wholePage.setOnAction(e -> {
            selection.setVisible(false);
            updateScanButtonText();
        });
        scanButton.getStyleClass().add("primary");
        scanButton.setGraphic(Icons.of(Icons.SCAN, 15));
        scanButton.setDisable(true);
        scanButton.setOnAction(e -> runScan());
        progress.setVisible(false);
        progress.setPrefSize(22, 22);

        ocrText.setEditable(false);
        ocrText.setWrapText(true);
        ocrText.setPrefRowCount(4);
        ocrText.setPromptText("Text read from the document appears here");
        candidates.setPrefHeight(104);
        candidates.getStyleClass().add("boxed-list");
        candidates.setPlaceholder(new Label("No dates found yet"));
        candidates.getSelectionModel().selectedItemProperty().addListener((obs, old, c) -> {
            if (c != null) {
                documentDate.setValue(c.date());
            }
        });
        documentDate.valueProperty().addListener((obs, old, d) -> updateDueHint());
        documentDate.setMaxWidth(Double.MAX_VALUE);
        recurrence.getItems().setAll(Recurrence.values());
        recurrence.setMaxWidth(Double.MAX_VALUE);
        dueHint.getStyleClass().addAll("muted", "small");
        dueHint.setWrapText(true);

        HBox dateRow = new HBox(10, labelled("Date on the document", documentDate), labelled("Repeats", recurrence));
        dateRow.getChildren().forEach(n -> HBox.setHgrow(n, javafx.scene.layout.Priority.ALWAYS));

        VBox steps = new VBox(10,
                step(1, "Choose the document"), dropZone, labelled("Document type", typeBox),
                gap(),
                step(2, "Read the date"), new HBox(8, scanButton, wholePage, progress),
                labelled("Text found", ocrText),
                labelled("Dates found, best match first. Click one to use it.", candidates),
                gap(),
                step(3, "Check and create the chore"),
                labelled("Chore title", title), dateRow, dueHint);
        steps.setPadding(new Insets(0, 12, 0, 0));
        ScrollPane scroll = new ScrollPane(steps);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setPrefSize(380, 590);
        return scroll;
    }

    private static HBox step(int number, String text) {
        Label n = new Label(String.valueOf(number));
        n.getStyleClass().add("step-number");
        Label l = new Label(text);
        l.getStyleClass().add("section-title");
        HBox box = new HBox(8, n, l);
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }

    private static VBox labelled(String label, Node control) {
        Label l = new Label(label);
        l.getStyleClass().add("form-label");
        l.setWrapText(true);
        return new VBox(4, l, control);
    }

    private static Region gap() {
        Region r = new Region();
        r.setMinHeight(6);
        return r;
    }

    // ------------------------------------------------------------ behaviour

    private void loadFile(Path chosen) {
        BufferedImage loaded;
        try {
            loaded = DocumentImages.load(chosen);
        } catch (OcrException ex) {
            Alerts.error(window(), "Couldn't open the document", ex);
            return;
        }
        image = loaded;
        file = chosen;
        dropZone.showChosen(chosen);
        preview.setImage(SwingFXUtils.toFXImage(image, null));
        previewArea.getChildren().get(1).setVisible(true);
        selection.setVisible(false);
        scanButton.setDisable(false);
        ocrText.clear();
        candidates.getItems().clear();
        updateScanButtonText();
    }

    private void runScan() {
        java.awt.Rectangle region = selectedRegion();
        DocumentType type = typeBox.getValue();
        BufferedImage img = image;
        Task<ScanResult> task = new Task<>() {
            @Override
            protected ScanResult call() throws Exception {
                return documents.scan(img, region, type);
            }
        };
        task.setOnSucceeded(e -> {
            ScanResult r = task.getValue();
            ocrText.setText(r.text().strip());
            candidates.getItems().setAll(r.candidates());
            busy(false);
            if (r.candidates().isEmpty()) {
                Alerts.info(window(), "No date found",
                        "No date could be read here. Try a tighter box around the date, or type the date in yourself.");
            } else {
                candidates.getSelectionModel().select(0);
            }
        });
        task.setOnFailed(e -> {
            busy(false);
            Alerts.error(window(), "Scan failed", task.getException());
        });
        busy(true);
        Thread t = new Thread(task, "ocr");
        t.setDaemon(true);
        t.start();
    }

    /** The selection box converted from preview pixels to real image pixels, or null for the whole page. */
    private java.awt.Rectangle selectedRegion() {
        if (!hasSelection()) {
            return null;
        }
        double scale = image.getWidth() / preview.getBoundsInParent().getWidth();
        return new java.awt.Rectangle(
                (int) (selection.getX() * scale), (int) (selection.getY() * scale),
                (int) (selection.getWidth() * scale), (int) (selection.getHeight() * scale));
    }

    private boolean hasSelection() {
        return selection.isVisible() && selection.getWidth() >= 5 && selection.getHeight() >= 5;
    }

    private void applyTypeDefaults(DocumentType type) {
        title.setText(type.choreTitle());
        recurrence.setValue(type.defaultRecurrence());
        updateDueHint();
    }

    private void updateDueHint() {
        DocumentType type = typeBox.getValue();
        if (documentDate.getValue() == null || type == null) {
            dueHint.setText("");
            return;
        }
        LocalDate due = type.choreDueDate(documentDate.getValue(), LocalDate.now());
        dueHint.setText(type == DocumentType.BIRTH_CERTIFICATE
                ? "The chore will be due on the next birthday: " + due
                : "The chore will be due on " + due);
    }

    private void updateScanButtonText() {
        scanButton.setText(hasSelection() ? "Scan selected area" : "Scan whole page");
    }

    private void busy(boolean on) {
        progress.setVisible(on);
        scanButton.setDisable(on);
    }

    private double clampX(double x) {
        return Math.max(0, Math.min(x, preview.getBoundsInParent().getWidth()));
    }

    private double clampY(double y) {
        return Math.max(0, Math.min(y, preview.getBoundsInParent().getHeight()));
    }

    private Window window() {
        return getDialogPane().getScene().getWindow();
    }
}
