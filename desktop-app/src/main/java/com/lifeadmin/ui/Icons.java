package com.lifeadmin.ui;

import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.SnapshotParameters;
import javafx.scene.image.Image;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.SVGPath;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;

/**
 * Simple line icons drawn on a 24x24 grid. They are coloured from the
 * stylesheet through the {@code icon} style class, so they follow light and
 * dark mode automatically.
 */
public final class Icons {

    public static final String PLUS = "M12 5v14M5 12h14";
    public static final String SEARCH = "M11 4a7 7 0 1 0 0 14a7 7 0 1 0 0-14z M20 20l-4.2-4.2";
    public static final String SCAN = "M4 8V6a2 2 0 0 1 2-2h2 M16 4h2a2 2 0 0 1 2 2v2 M20 16v2a2 2 0 0 1-2 2h-2 M8 20H6a2 2 0 0 1-2-2v-2 M8 12h8";
    public static final String LIST = "M9 6h11 M9 12h11 M9 18h11 M4.5 6l.01 0 M4.5 12l.01 0 M4.5 18l.01 0";
    public static final String CALENDAR = "M6 5h12a2 2 0 0 1 2 2v11a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2z M4 10h16 M8 3v4 M16 3v4";
    public static final String ALERT = "M12 3a9 9 0 1 0 0 18a9 9 0 1 0 0-18z M12 8v5 M12 16.2v.01";
    public static final String CHECK_CIRCLE = "M12 3a9 9 0 1 0 0 18a9 9 0 1 0 0-18z M8.5 12.2l2.4 2.4l4.6-4.8";
    public static final String ALL = "M5 4h14a1 1 0 0 1 1 1v14a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1V5a1 1 0 0 1 1-1z M4 9.5h16 M4 14.5h16";
    public static final String CHECK = "M5 12.5l4.5 4.5L19 7.5";
    public static final String CLOCK = "M12 3a9 9 0 1 0 0 18a9 9 0 1 0 0-18z M12 7.5v4.5l3 2";
    public static final String PAPERCLIP = "M20 11.5l-8.2 8.2a5 5 0 0 1-7.1-7.1l8.2-8.2a3.3 3.3 0 0 1 4.7 4.7l-8.2 8.2a1.7 1.7 0 0 1-2.4-2.4l7.5-7.5";
    public static final String REPEAT = "M17 3l3 3-3 3 M4 11V9.5A3.5 3.5 0 0 1 7.5 6H20 M7 21l-3-3 3-3 M20 13v1.5a3.5 3.5 0 0 1-3.5 3.5H4";
    public static final String MOON = "M20 14.5A8 8 0 1 1 9.5 4a6.5 6.5 0 0 0 10.5 10.5z";
    public static final String EDIT = "M4 20h4L19 9l-4-4L4 16z M13.5 6.5l4 4";
    public static final String TRASH = "M4 7h16 M10 11v6 M14 11v6 M6 7l1 13h10l1-13 M9 7V4h6v3";
    public static final String PLAY = "M8 5l11 7-11 7z";
    public static final String UNDO = "M9 14L4 9l5-5 M4 9h11a5 5 0 0 1 0 10h-3";
    public static final String FILE = "M14 3H7a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V8z M14 3v5h5 M9 13h6 M9 17h4";
    public static final String UPLOAD = "M14 3H7a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V8z M14 3v5h5 M12 18v-6 M9.5 14.5L12 12l2.5 2.5";
    public static final String OPEN = "M14 4h6v6 M20 4l-9 9 M18 14v5a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1V7a1 1 0 0 1 1-1h5";
    public static final String LOGOUT = "M15 4h3a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2h-3 M10 8l-4 4 4 4 M6 12h10";
    public static final String EYE = "M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12z M12 9a3 3 0 1 0 0 6a3 3 0 1 0 0-6z";
    public static final String EYE_OFF = "M3 3l18 18 M10.6 5.1A10 10 0 0 1 12 5c6.5 0 10 7 10 7a17 17 0 0 1-3.2 4.2 "
            + "M6.6 6.6C3.8 8.4 2 12 2 12s3.5 7 10 7a9.7 9.7 0 0 0 5.4-1.6 M9.9 9.9a3 3 0 0 0 4.2 4.2";
    public static final String QR = "M4 4h6v6H4z M14 4h6v6h-6z M4 14h6v6H4z M14 14h2v2h-2z M18 18h2v2h-2z M14 18h2 M18 14h2";
    public static final String SHIELD = "M12 3l8 3v6c0 5-3.5 8-8 9-4.5-1-8-4-8-9V6z M9 12l2 2 4-4";
    public static final String FLASK = "M9 3h6 M10 3v6L5 18a2 2 0 0 0 1.8 3h10.4A2 2 0 0 0 19 18l-5-9V3 M7.5 14h9";
    public static final String MAIL = "M4 6h16a1 1 0 0 1 1 1v10a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1V7a1 1 0 0 1 1-1z M3 7l9 6 9-6";
    public static final String USER = "M12 4a4 4 0 1 0 0 8a4 4 0 1 0 0-8z M5 20c0-3.5 3-6 7-6s7 2.5 7 6";
    public static final String ID_CARD = "M4 5h16a1 1 0 0 1 1 1v12a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1V6a1 1 0 0 1 1-1z "
            + "M8 9.5a1.8 1.8 0 1 0 0 3.6a1.8 1.8 0 1 0 0-3.6z M5.5 16c.4-1.5 1.3-2.2 2.5-2.2s2.1.7 2.5 2.2 M13 10h5 M13 14h4";
    public static final String LOCK = "M6 11h12a1 1 0 0 1 1 1v7a1 1 0 0 1-1 1H6a1 1 0 0 1-1-1v-7a1 1 0 0 1 1-1z M8 11V8a4 4 0 0 1 8 0v3";
    public static final String HISTORY ="M3 12a9 9 0 1 0 3-6.7 M3 4v5h5 M12 8v4l3 2";
    public static final String INBOX ="M4 13l3-8h10l3 8 M4 13v5a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-5 M4 13h4.5l1 2h5l1-2H20";

    private Icons() {
    }

    /** An icon of {@code size} pixels, coloured by CSS ({@code .icon}). */
    public static Node of(String path, double size) {
        SVGPath svg = new SVGPath();
        svg.setContent(path);
        svg.getStyleClass().add("icon");
        double scale = size / 24.0;
        svg.setScaleX(scale);
        svg.setScaleY(scale);
        StackPane box = new StackPane(new Group(svg));
        box.setMinSize(size, size);
        box.setPrefSize(size, size);
        box.setMaxSize(size, size);
        box.setAlignment(Pos.CENTER);
        return box;
    }

    /** The LifeAdmin logo: a white tick on a calm blue rounded square. Styled inline so it also works off-screen. */
    public static StackPane logo(double size) {
        SVGPath tick = new SVGPath();
        tick.setContent(CHECK);
        tick.setFill(Color.TRANSPARENT);
        tick.setStroke(Color.WHITE);
        tick.setStrokeWidth(2.8);
        tick.setStrokeLineCap(StrokeLineCap.ROUND);
        tick.setStrokeLineJoin(StrokeLineJoin.ROUND);
        double scale = size * 0.62 / 24.0;
        tick.setScaleX(scale);
        tick.setScaleY(scale);
        StackPane box = new StackPane(new Group(tick));
        box.setStyle("-fx-background-color: linear-gradient(to bottom right, #4f7cab, #345d87);"
                + "-fx-background-radius: " + (size * 0.26) + ";");
        box.setMinSize(size, size);
        box.setPrefSize(size, size);
        box.setMaxSize(size, size);
        return box;
    }

    /** The logo as an image, for the window and taskbar icon. */
    public static Image appIcon(double size) {
        StackPane logo = logo(size);
        new javafx.scene.Scene(new Group(logo), Color.TRANSPARENT);
        logo.applyCss();
        logo.layout();
        SnapshotParameters params = new SnapshotParameters();
        params.setFill(Color.TRANSPARENT);
        return logo.snapshot(params, null);
    }
}
