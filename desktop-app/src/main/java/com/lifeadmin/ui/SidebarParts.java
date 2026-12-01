package com.lifeadmin.ui;

import com.lifeadmin.model.User;
import javafx.animation.TranslateTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.util.Locale;

/** Pieces shared by the student and authority sidebars. */
public final class SidebarParts {

    private SidebarParts() {
    }

    /** Logo and app name at the top of the sidebar. */
    public static HBox brand() {
        Label name = new Label("LifeAdmin");
        name.getStyleClass().add("brand-name");
        HBox brand = new HBox(10, Icons.logo(24), name);
        brand.setAlignment(Pos.CENTER_LEFT);
        brand.setPadding(new Insets(2, 8, 14, 8));
        return brand;
    }

    /** Thin line used above the account area. */
    public static Region divider() {
        Region divider = new Region();
        divider.getStyleClass().add("nav-divider");
        VBox.setMargin(divider, new Insets(4, 4, 6, 4));
        return divider;
    }

    /** Who is logged in, with a Log out button. */
    public static HBox accountRow(User user, String title, String subtitle, Runnable onLogout) {
        Label avatar = new Label(initials(user));
        avatar.getStyleClass().add("avatar");
        Label name = new Label(title);
        name.setTooltip(new Tooltip(user.getEmail()));
        name.getStyleClass().add("account-name");
        name.setMinWidth(0);
        Label sub = new Label(subtitle);
        sub.getStyleClass().add("account-sub");
        VBox text = new VBox(0, name, sub);
        text.setMinWidth(0);
        HBox.setHgrow(text, Priority.ALWAYS);
        Button logout = new Button(null, Icons.of(Icons.LOGOUT, 15));
        logout.setId("logout-button");
        logout.getStyleClass().add("quiet");
        logout.setTooltip(new Tooltip("Log out"));
        logout.setOnAction(e -> onLogout.run());
        HBox row = new HBox(9, avatar, text, logout);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(4, 4, 6, 8));
        return row;
    }

    /** "Dark mode" with a Windows-style switch. Remembers the choice. */
    public static HBox darkModeRow() {
        Region knob = new Region();
        knob.getStyleClass().add("switch-knob");
        StackPane track = new StackPane(knob);
        track.getStyleClass().add("switch-track");
        StackPane.setAlignment(knob, Pos.CENTER_LEFT);
        StackPane.setMargin(knob, new Insets(0, 0, 0, 4));
        if (Styles.isDark()) {
            track.getStyleClass().add("on");
            knob.setTranslateX(18);
        }
        Label label = new Label("Dark mode");
        Region grow = new Region();
        HBox.setHgrow(grow, Priority.ALWAYS);
        HBox row = new HBox(10, Icons.of(Icons.MOON, 17), label, grow, track);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(6, 10, 4, 13));
        row.setStyle("-fx-cursor: hand;");
        row.setOnMouseClicked(e -> {
            boolean on = !Styles.isDark();
            Styles.setDark(on, row.getScene());
            track.getStyleClass().remove("on");
            if (on) {
                track.getStyleClass().add("on");
            }
            TranslateTransition slide = new TranslateTransition(Duration.millis(140), knob);
            slide.setToX(on ? 18 : 0);
            slide.play();
        });
        return row;
    }

    /** "AS" for asha@..., or "HG" for "Hostel Gate Guard". */
    static String initials(User user) {
        String source = user.getName() != null && !user.getName().isBlank()
                ? user.getName() : user.getEmail().split("@")[0];
        String[] words = source.trim().split("[\\s._-]+");
        String result = words.length >= 2
                ? "" + words[0].charAt(0) + words[1].charAt(0)
                : source.substring(0, Math.min(2, source.length()));
        return result.toUpperCase(Locale.ROOT);
    }
}
