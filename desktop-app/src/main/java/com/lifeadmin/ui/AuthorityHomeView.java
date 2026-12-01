package com.lifeadmin.ui;

import com.lifeadmin.model.User;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * What guards, wardens and staff see after logging in. Only scanning and
 * scan history: no chores, no documents. (Scanning itself arrives in Phase 6.)
 */
public class AuthorityHomeView extends BorderPane {

    public AuthorityHomeView(User user, Runnable onLogout) {
        ToggleGroup nav = new ToggleGroup();
        ToggleButton scan = navItem("Scan student ID", Icons.SCAN, nav);
        ToggleButton history = navItem("Scan history", Icons.HISTORY, nav);
        scan.setSelected(true);
        nav.selectedToggleProperty().addListener((o, old, now) -> {
            if (now == null) {
                old.setSelected(true);
            }
        });

        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);
        String who = user.getName() == null ? "Authority" : user.getName();
        VBox sidebar = new VBox(2, SidebarParts.brand(), scan, history, spacer,
                SidebarParts.divider(), SidebarParts.accountRow(user, who, "Authority", onLogout),
                SidebarParts.darkModeRow());
        sidebar.getStyleClass().add("sidebar");
        sidebar.setPrefWidth(236);
        sidebar.setMinWidth(236);

        Label title = new Label("Scan student ID");
        title.getStyleClass().add("page-title");
        title.setId("authority-title");
        Label subtitle = new Label("Logged in as " + who);
        subtitle.getStyleClass().add("page-subtitle");

        StackPane tile = new StackPane(Icons.of(Icons.QR, 28));
        tile.getStyleClass().addAll("tile", "tile-blue");
        tile.setMinSize(56, 56);
        tile.setMaxSize(56, 56);
        Label cardTitle = new Label("Scanning is coming soon");
        cardTitle.getStyleClass().add("empty-title");
        Label cardText = new Label("Your authority account works. Scanning a student's QR code with the "
                + "webcam, an image or a typed code arrives in Phase 6.");
        cardText.getStyleClass().add("muted");
        cardText.setWrapText(true);
        cardText.setMaxWidth(420);
        cardText.setStyle("-fx-text-alignment: center;");
        VBox card = new VBox(tile, cardTitle, cardText);
        card.getStyleClass().addAll("card", "placeholder-card");
        card.setAlignment(Pos.CENTER);
        card.setMaxWidth(560);

        VBox content = new VBox(new VBox(title, subtitle), card);
        content.getStyleClass().add("content-area");
        VBox.setMargin(card, new Insets(10, 0, 0, 0));

        setLeft(sidebar);
        setCenter(content);
    }

    private static ToggleButton navItem(String text, String icon, ToggleGroup group) {
        Region indicator = new Region();
        indicator.getStyleClass().add("nav-indicator");
        Label label = new Label(text);
        label.getStyleClass().add("nav-label");
        HBox graphic = new HBox(10, indicator, Icons.of(icon, 17), label);
        graphic.setAlignment(Pos.CENTER_LEFT);
        ToggleButton b = new ToggleButton();
        b.setGraphic(graphic);
        b.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        b.getStyleClass().setAll("nav-item");
        b.setToggleGroup(group);
        b.setMaxWidth(Double.MAX_VALUE);
        graphic.prefWidthProperty().bind(b.widthProperty().subtract(12));
        return b;
    }
}
