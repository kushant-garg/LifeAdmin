package com.lifeadmin.ui;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.input.DragEvent;
import javafx.scene.input.Dragboard;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

import java.io.File;
import java.nio.file.Path;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * A dashed area that accepts a file by drag and drop, with a "Browse..."
 * button for picking a file the usual way. It lights up blue while a file is
 * dragged over it, red if the file is the wrong type, and green once a file
 * has been chosen.
 */
public class DropZone extends VBox {

    private final Label title = new Label();
    private final Label subtitle = new Label();
    private final String idleTitle;
    private final String idleSubtitle;
    private final Predicate<Path> accepts;
    private final String rejectMessage;
    private final Consumer<Path> onFile;
    private final FileChooser.ExtensionFilter[] filters;

    /**
     * @param large         big layout (icon above text) or a compact single row
     * @param idleTitle     main text, e.g. "Drag your document here"
     * @param idleSubtitle  hint under it (large layout only), may be empty
     * @param accepts       which files are allowed
     * @param rejectMessage shown when a disallowed file is dragged over
     * @param onFile        called with the chosen file
     */
    public DropZone(boolean large, String idleTitle, String idleSubtitle, Predicate<Path> accepts,
                    String rejectMessage, Consumer<Path> onFile, FileChooser.ExtensionFilter... filters) {
        this.idleTitle = idleTitle;
        this.idleSubtitle = idleSubtitle;
        this.accepts = accepts;
        this.rejectMessage = rejectMessage;
        this.onFile = onFile;
        this.filters = filters;
        getStyleClass().add("drop-zone");

        title.getStyleClass().add("drop-title");
        subtitle.getStyleClass().addAll("muted", "small");
        subtitle.setWrapText(true);
        Button browse = new Button("Browse...");
        browse.setOnAction(e -> browse());

        if (large) {
            Label or = new Label("or");
            or.getStyleClass().addAll("muted", "small");
            HBox browseRow = new HBox(8, or, browse);
            browseRow.setAlignment(Pos.CENTER);
            getChildren().addAll(Icons.of(Icons.UPLOAD, 30), title, subtitle, browseRow);
            setSpacing(6);
            setAlignment(Pos.CENTER);
            setMinHeight(170);
        } else {
            HBox row = new HBox(8, Icons.of(Icons.PAPERCLIP, 16), title, new Pane(), browse);
            HBox.setHgrow(row.getChildren().get(2), javafx.scene.layout.Priority.ALWAYS);
            row.setAlignment(Pos.CENTER_LEFT);
            getChildren().add(row);
            setPadding(new javafx.geometry.Insets(8, 10, 8, 12));
        }
        reset();
        enableDrop(this, accepts, this::chosen, this::setDragState);
    }

    /** Shows the name of a file that was chosen some other way (e.g. dropped on the main window). */
    public void showChosen(Path file) {
        setState("ok");
        title.setText(file.getFileName().toString());
        subtitle.setText("Loaded. Drop another file to replace it.");
    }

    public void reset() {
        setState(null);
        title.setText(idleTitle);
        subtitle.setText(idleSubtitle);
        subtitle.setVisible(!idleSubtitle.isEmpty());
        subtitle.setManaged(!idleSubtitle.isEmpty());
    }

    private void chosen(Path file) {
        onFile.accept(file);
    }

    private void browse() {
        FileChooser fc = new FileChooser();
        fc.setTitle("Choose a file");
        fc.getExtensionFilters().addAll(filters);
        File f = fc.showOpenDialog(getScene().getWindow());
        if (f == null) {
            return;
        }
        if (!accepts.test(f.toPath())) {
            Alerts.warn(getScene().getWindow(), "Can't use this file", rejectMessage);
            return;
        }
        chosen(f.toPath());
    }

    private void setDragState(DragState state) {
        switch (state) {
            case OVER -> {
                setState("over");
                title.setText("Release to add");
            }
            case REJECTED -> {
                setState("bad");
                title.setText(rejectMessage);
            }
            case IDLE -> reset();
        }
    }

    private void setState(String state) {
        getStyleClass().removeAll("over", "bad", "ok");
        if (state != null) {
            getStyleClass().add(state);
        }
    }

    // ------------------------------------------------------------ shared drop handling

    public enum DragState { IDLE, OVER, REJECTED }

    /**
     * Makes any node accept a single dropped file. Used by drop zones and by
     * the scan preview area.
     */
    public static void enableDrop(Node target, Predicate<Path> accepts, Consumer<Path> onFile,
                                  Consumer<DragState> feedback) {
        target.addEventHandler(DragEvent.DRAG_OVER, e -> {
            Path file = firstFile(e.getDragboard());
            if (file != null) {
                if (accepts.test(file)) {
                    e.acceptTransferModes(TransferMode.COPY);
                    feedback.accept(DragState.OVER);
                } else {
                    feedback.accept(DragState.REJECTED);
                }
                e.consume();
            }
        });
        target.addEventHandler(DragEvent.DRAG_EXITED, e -> feedback.accept(DragState.IDLE));
        target.addEventHandler(DragEvent.DRAG_DROPPED, e -> {
            Path file = firstFile(e.getDragboard());
            boolean ok = file != null && accepts.test(file);
            e.setDropCompleted(ok);
            e.consume();
            feedback.accept(DragState.IDLE);
            if (ok) {
                onFile.accept(file);
            }
        });
    }

    /** The first dragged file, or null if the drag holds no files. */
    public static Path firstFile(Dragboard db) {
        if (db == null || !db.hasFiles() || db.getFiles().isEmpty()) {
            return null;
        }
        return db.getFiles().get(0).toPath();
    }

    /** True if the node is, or sits inside, a drop zone (so the window-wide drop should stay out of the way). */
    public static boolean isInsideDropZone(Node node) {
        for (Node n = node; n != null; n = n.getParent()) {
            if (n instanceof DropZone || n.getProperties().containsKey(DropZone.class)) {
                return true;
            }
        }
        return false;
    }

    /** Marks a custom drop target so the window-wide drop ignores it. */
    public static void markAsDropTarget(Node node) {
        node.getProperties().put(DropZone.class, Boolean.TRUE);
    }
}
