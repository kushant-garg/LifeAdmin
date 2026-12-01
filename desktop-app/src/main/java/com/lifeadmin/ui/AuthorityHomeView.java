package com.lifeadmin.ui;

import com.lifeadmin.model.User;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * What guards, wardens and staff see after logging in: scanning and scan
 * history only. No chores, no documents.
 */
public class AuthorityHomeView extends BorderPane {

    private final AppContext ctx;
    private final User user;
    private final String who;
    private AuthorityScanView scanView;

    public AuthorityHomeView(AppContext ctx, User user, Runnable onLogout) {
        this.ctx = ctx;
        this.user = user;
        this.who = user.getName() == null ? "Authority" : user.getName();

        ToggleGroup nav = new ToggleGroup();
        ToggleButton scan = navItem("Scan student ID", Icons.SCAN, nav);
        ToggleButton history = navItem("Scan history", Icons.HISTORY, nav);
        scan.setId("nav-scan");
        history.setId("nav-history");
        nav.selectedToggleProperty().addListener((o, old, now) -> {
            if (now == null) {
                old.setSelected(true);
            } else if (now == scan) {
                showScan();
            } else {
                showHistory();
            }
        });

        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);
        VBox sidebar = new VBox(2, SidebarParts.brand(), scan, history, spacer,
                SidebarParts.divider(), SidebarParts.accountRow(user, who, "Authority", () -> {
                    dispose();
                    onLogout.run();
                }),
                SidebarParts.darkModeRow());
        sidebar.getStyleClass().add("sidebar");
        sidebar.setPrefWidth(236);
        sidebar.setMinWidth(236);
        setLeft(sidebar);
        scan.setSelected(true);
    }

    private void showScan() {
        if (scanView == null) {
            scanView = new AuthorityScanView(ctx, who);
        }
        setCenter(scanView);
    }

    private void showHistory() {
        if (scanView != null) {
            scanView.dispose(); // camera off while looking at history
        }
        setCenter(historyView());
    }

    /** The scan history page (Phase 7). */
    protected Node historyView() {
        return new ScanHistoryView(ctx, user);
    }

    /** Turns the camera off. */
    public void dispose() {
        if (scanView != null) {
            scanView.dispose();
        }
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
