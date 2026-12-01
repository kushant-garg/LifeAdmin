package com.lifeadmin.ui;

import com.lifeadmin.model.User;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

/** Scan history for authorities. (Filled in by Phase 7.) */
public class ScanHistoryView extends VBox {

    public ScanHistoryView(AppContext ctx, User user) {
        Label title = new Label("Scan history");
        title.getStyleClass().add("page-title");
        Label soon = new Label("The scan log arrives in Phase 7.");
        soon.getStyleClass().add("muted");
        getChildren().addAll(title, soon);
        getStyleClass().add("content-area");
        setAlignment(Pos.TOP_LEFT);
    }
}
