package com.lifeadmin.ui;

import com.lifeadmin.dao.ScanLogDao.Entry;
import com.lifeadmin.model.User;
import com.lifeadmin.service.ScanService;
import com.lifeadmin.util.Background;
import javafx.beans.property.SimpleObjectProperty;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Rectangle;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** Scan history for authorities: the latest 200 scans, newest first. */
public class ScanHistoryView extends VBox {

    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("d MMM, HH:mm:ss");

    private final AppContext ctx;
    private final TableView<Entry> table = new TableView<>();
    private final CheckBox onlyMine = new CheckBox("Only my scans");
    private final Label todayTotal = new Label("0");
    private final Label todayValid = new Label("0");
    private final Label todayInvalid = new Label("0");

    public ScanHistoryView(AppContext ctx, User user) {
        this.ctx = ctx;
        Label title = new Label("Scan history");
        title.getStyleClass().add("page-title");
        Label subtitle = new Label("The latest " + com.lifeadmin.service.ScanLogService.HISTORY_LIMIT + " scans, newest first");
        subtitle.getStyleClass().add("page-subtitle");
        onlyMine.setId("history-only-mine");
        onlyMine.setOnAction(e -> load());
        Button refresh = new Button("Refresh", Icons.of(Icons.REPEAT, 14));
        refresh.setOnAction(e -> load());
        Region grow = new Region();
        HBox.setHgrow(grow, Priority.ALWAYS);
        HBox header = new HBox(10, new VBox(title, subtitle), grow, onlyMine, refresh);
        header.setAlignment(Pos.BOTTOM_LEFT);

        HBox stats = new HBox(12,
                stat(todayTotal, "Scans today", Icons.SCAN, "tile-blue"),
                stat(todayValid, "Valid today", Icons.CHECK, "tile-green"),
                stat(todayInvalid, "Rejected today", Icons.ALERT, "tile-red"));

        StackPane card = new StackPane(buildTable());
        card.getStyleClass().add("card");
        Rectangle clip = new Rectangle();
        clip.setArcWidth(16);
        clip.setArcHeight(16);
        clip.widthProperty().bind(card.widthProperty());
        clip.heightProperty().bind(card.heightProperty());
        card.setClip(clip);
        VBox.setVgrow(card, Priority.ALWAYS);

        getChildren().addAll(header, stats, card);
        getStyleClass().add("content-area");
        load();
    }

    private HBox stat(Label number, String text, String icon, String tint) {
        number.getStyleClass().add("stat-number");
        Label l = new Label(text);
        l.getStyleClass().add("stat-label");
        StackPane tile = new StackPane(Icons.of(icon, 17));
        tile.getStyleClass().addAll("tile", tint);
        HBox card = new HBox(tile, new VBox(-2, number, l));
        card.setAlignment(Pos.CENTER_LEFT);
        card.getStyleClass().addAll("card", "stat-card");
        card.setStyle("-fx-cursor: default;");
        HBox.setHgrow(card, Priority.ALWAYS);
        card.setMaxWidth(Double.MAX_VALUE);
        return card;
    }

    private TableView<Entry> buildTable() {
        TableColumn<Entry, Entry> when = column("Time", 150, e -> new Label(WHEN.format(e.scannedAt())));
        TableColumn<Entry, Entry> result = column("Result", 190, e -> {
            ScanService.Status s = ScanService.Status.valueOf(e.result());
            Label pill = new Label(s.ok() ? "Valid" : s.label());
            pill.getStyleClass().addAll("pill", s.ok() ? "pill-done" : s == ScanService.Status.EXPIRED ? "pill-soon" : "pill-overdue");
            return pill;
        });
        TableColumn<Entry, Entry> student = column("Student", 260, e -> {
            if (e.studentId() == null) {
                Label none = new Label("Unknown");
                none.getStyleClass().add("muted");
                return none;
            }
            Label name = new Label(e.studentName() == null ? "(no name)" : e.studentName());
            name.getStyleClass().add("chore-title");
            Label roll = new Label(e.studentRoll() == null ? "" : e.studentRoll());
            roll.getStyleClass().add("chore-meta");
            return new VBox(1, name, roll);
        });
        TableColumn<Entry, Entry> by = column("Scanned by", 180, e -> new Label(e.scannerName()));
        table.getColumns().setAll(List.of(when, result, student, by));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setPlaceholder(new Label("No scans yet."));
        table.setId("history-table");
        return table;
    }

    private static TableColumn<Entry, Entry> column(String title, double width,
                                                    java.util.function.Function<Entry, javafx.scene.Node> cell) {
        TableColumn<Entry, Entry> c = new TableColumn<>(title);
        c.setCellValueFactory(d -> new SimpleObjectProperty<>(d.getValue()));
        c.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(Entry e, boolean empty) {
                super.updateItem(e, empty);
                setGraphic(empty || e == null ? null : cell.apply(e));
            }
        });
        c.setPrefWidth(width);
        c.setSortable(false);
        return c;
    }

    private void load() {
        boolean mine = onlyMine.isSelected();
        Background.run(() -> ctx.scanLog().history(mine), entries -> {
            table.getItems().setAll(entries);
            LocalDate today = LocalDate.now();
            List<Entry> t = entries.stream().filter(e -> e.scannedAt().toLocalDate().equals(today)).toList();
            todayTotal.setText(String.valueOf(t.size()));
            long valid = t.stream().filter(e -> e.result().equals(ScanService.Status.VALID.name())).count();
            todayValid.setText(String.valueOf(valid));
            todayInvalid.setText(String.valueOf(t.size() - valid));
        }, e -> Alerts.error(getScene() == null ? null : getScene().getWindow(), "Couldn't load the scan history", e));
    }
}
