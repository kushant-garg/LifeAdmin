package com.lifeadmin.ui;

import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.TextArea;
import javafx.stage.Window;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.Optional;

/** Message boxes in the app's own style. */
public final class Alerts {

    private Alerts() {
    }

    public static void info(Window owner, String title, String message) {
        show(owner, Alert.AlertType.INFORMATION, title, message);
    }

    public static void warn(Window owner, String title, String message) {
        show(owner, Alert.AlertType.WARNING, title, message);
    }

    public static void error(Window owner, String title, Throwable t) {
        Alert a = create(owner, Alert.AlertType.ERROR, title, t.getMessage() == null ? t.toString() : t.getMessage());
        StringWriter trace = new StringWriter();
        t.printStackTrace(new PrintWriter(trace));
        TextArea details = new TextArea(trace.toString());
        details.setEditable(false);
        a.getDialogPane().setExpandableContent(details);
        a.showAndWait();
    }

    public static boolean confirm(Window owner, String title, String message) {
        ButtonType yes = new ButtonType("Yes", ButtonBar.ButtonData.OK_DONE);
        ButtonType no = new ButtonType("No", ButtonBar.ButtonData.CANCEL_CLOSE);
        Alert a = create(owner, Alert.AlertType.CONFIRMATION, title, message);
        a.getButtonTypes().setAll(yes, no);
        Optional<ButtonType> r = a.showAndWait();
        return r.isPresent() && r.get() == yes;
    }

    private static void show(Window owner, Alert.AlertType type, String title, String message) {
        create(owner, type, title, message).showAndWait();
    }

    private static Alert create(Window owner, Alert.AlertType type, String title, String message) {
        Alert a = new Alert(type, message);
        if (owner != null) {
            a.initOwner(owner);
        }
        Styles.apply(a);
        a.setTitle(title);
        a.setHeaderText(title);
        a.setGraphic(null);
        a.getDialogPane().setMinWidth(420);
        return a;
    }
}
