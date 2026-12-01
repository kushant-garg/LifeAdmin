package com.lifeadmin.ui;

import com.lifeadmin.model.Chore;
import com.lifeadmin.model.ChoreStatus;
import com.lifeadmin.model.Document;
import com.lifeadmin.model.DocumentType;
import com.lifeadmin.model.Recurrence;
import com.lifeadmin.model.User;
import com.lifeadmin.ocr.DocumentImages;
import com.lifeadmin.service.ChoreFilter;
import com.lifeadmin.service.ChoreService;
import com.lifeadmin.service.DocumentService;
import com.lifeadmin.util.Background;
import javafx.application.HostServices;
import javafx.beans.property.SimpleObjectProperty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.input.DragEvent;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import javafx.stage.Window;

import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

/**
 * The main window: a Windows Settings style sidebar on the left, and on the
 * right a header, summary cards, the chore list and a details panel. A
 * document can be dropped anywhere on the window to scan it.
 */
public class DashboardView extends StackPane {

    private static final DateTimeFormatter SHORT_DATE = DateTimeFormatter.ofPattern("d MMM yyyy");
    private static final DateTimeFormatter LONG_DATE = DateTimeFormatter.ofPattern("EEE, d MMM yyyy");
    private static final DateTimeFormatter TODAY = DateTimeFormatter.ofPattern("EEEE, d MMMM");
    private static final int DUE_SOON_DAYS = 3;
    private static final String[] CATEGORY_COLOURS =
            {"#7d9cc0", "#a08cb8", "#8bb39a", "#c9a77a", "#c48f8f", "#8fb5b5", "#a3a3a3"};

    private final ChoreService chores;
    private final DocumentService documents;
    private final HostServices hostServices;

    private final ToggleGroup nav = new ToggleGroup();
    private final Map<ChoreFilter, Label> navCounts = new EnumMap<>(ChoreFilter.class);
    private final Map<ChoreFilter, ToggleButton> navButtons = new EnumMap<>(ChoreFilter.class);
    private final TextField search = new TextField();
    private final Label pageTitle = new Label();
    private final Label pageSubtitle = new Label();
    private final Label overdueCount = new Label();
    private final Label soonCount = new Label();
    private final Label activeCount = new Label();
    private final Label doneCount = new Label();
    private final TableView<Chore> table = new TableView<>();
    private final VBox details = new VBox();
    private final StackPane dropOverlay = new StackPane();
    private final Label dropMessage = new Label();
    private final Label dropHint = new Label();

    private final User user;
    private final Runnable onLogout;

    private Map<Long, Integer> docCounts = Map.of();
    private List<String> categories = List.of();
    private long refreshSeq;
    private long selectAfterRefresh;

    /** Everything the screen shows, loaded together on the background worker. */
    private record Snapshot(List<Chore> shown, List<Chore> all, Map<Long, Integer> docCounts,
                            List<String> categories, boolean hasIdCard) {
    }

    private final AppContext ctx;
    private final BorderPane layout = new BorderPane();
    private VBox choresArea;
    private ToggleButton profileNav;
    private final StackPane qrLock = new StackPane();
    private boolean hasIdCard;
    private ChoreFilter lastFilter = ChoreFilter.ACTIVE;

    public DashboardView(AppContext ctx, User user, Runnable onLogout) {
        this.ctx = ctx;
        this.chores = ctx.chores();
        this.documents = ctx.documents();
        this.hostServices = ctx.host();
        this.user = user;
        this.onLogout = onLogout;

        layout.setLeft(sidebar());
        choresArea = content();
        layout.setCenter(choresArea);
        getChildren().addAll(layout, buildDropOverlay());
        installDropAnywhere();

        selectFilter(ChoreFilter.ACTIVE);
        refresh();
    }

    // ================================================================== sidebar

    private VBox sidebar() {
        HBox brand = SidebarParts.brand();

        search.setPromptText("Search chores");
        search.getStyleClass().add("search-box");
        search.textProperty().addListener((obs, old, now) -> refresh());
        Node searchIcon = Icons.of(Icons.SEARCH, 15);
        searchIcon.getStyleClass().add("search-icon");
        searchIcon.setMouseTransparent(true);
        StackPane searchBox = new StackPane(search, searchIcon);
        StackPane.setAlignment(searchIcon, Pos.CENTER_LEFT);
        VBox.setMargin(searchBox, new Insets(0, 2, 12, 2));

        VBox box = new VBox(2, brand, searchBox,
                navItem(ChoreFilter.ACTIVE, Icons.LIST),
                navItem(ChoreFilter.UPCOMING, Icons.CALENDAR),
                navItem(ChoreFilter.OVERDUE, Icons.ALERT),
                navItem(ChoreFilter.COMPLETED, Icons.CHECK_CIRCLE),
                navItem(ChoreFilter.ALL, Icons.ALL),
                SidebarParts.divider(),
                profileNav = navToggle("My profile", Icons.USER, null),
                qrNavItem());
        profileNav.setUserData("PROFILE");
        profileNav.setId("nav-profile");

        // Never allow "nothing selected". A chore list shows the chores; "My profile" shows the profile page.
        nav.selectedToggleProperty().addListener((obs, old, now) -> {
            if (now == null && old != null) {
                old.setSelected(true);
            } else if (now != null && now.getUserData() instanceof ChoreFilter f) {
                lastFilter = f;
                layout.setCenter(choresArea);
                refresh();
            } else if (now == profileNav) {
                showProfile();
            }
        });

        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);
        box.getChildren().addAll(spacer, SidebarParts.divider(),
                SidebarParts.accountRow(user, user.getEmail(), "Student · " + user.getRollNumber(), onLogout),
                SidebarParts.darkModeRow());
        box.getStyleClass().add("sidebar");
        box.setPrefWidth(236);
        box.setMinWidth(236);
        return box;
    }

    private ToggleButton navItem(ChoreFilter filter, String iconPath) {
        Label count = new Label();
        count.getStyleClass().add("nav-count");
        navCounts.put(filter, count);
        ToggleButton b = navToggle(filter == ChoreFilter.ALL ? "All chores" : filter.label(), iconPath, count);
        b.setUserData(filter);
        navButtons.put(filter, b);
        return b;
    }

    /** A sidebar entry: accent bar, icon, label and an optional thing on the right (count or lock). */
    private ToggleButton navToggle(String text, String iconPath, Node right) {
        ToggleButton b = new ToggleButton();
        b.setGraphic(navGraphic(text, iconPath, right, b));
        b.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        b.getStyleClass().setAll("nav-item");
        b.setToggleGroup(nav);
        b.setMaxWidth(Double.MAX_VALUE);
        return b;
    }

    private static HBox navGraphic(String text, String iconPath, Node right, javafx.scene.control.ButtonBase owner) {
        Region indicator = new Region();
        indicator.getStyleClass().add("nav-indicator");
        Label label = new Label(text);
        label.getStyleClass().add("nav-label");
        Region grow = new Region();
        HBox.setHgrow(grow, Priority.ALWAYS);
        HBox graphic = new HBox(10, indicator, Icons.of(iconPath, 17), label, grow);
        if (right != null) {
            graphic.getChildren().add(right);
        }
        graphic.setAlignment(Pos.CENTER_LEFT);
        graphic.prefWidthProperty().bind(owner.widthProperty().subtract(12));
        return graphic;
    }

    /** "My campus QR": opens the QR, or the profile page while it is still locked. */
    private Button qrNavItem() {
        qrLock.getChildren().setAll(Icons.of(Icons.LOCK, 13));
        qrLock.getStyleClass().add("nav-lock");
        Button b = new Button();
        b.setGraphic(navGraphic("My campus QR", Icons.QR, qrLock, b));
        b.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        b.getStyleClass().setAll("nav-item");
        b.setMaxWidth(Double.MAX_VALUE);
        b.setId("nav-qr");
        b.setOnAction(e -> openQr());
        return b;
    }

    private void showProfile() {
        layout.setCenter(new ProfileView(ctx, user, p -> setHasIdCard(p.hasIdCard()), this::openQr));
    }

    private void setHasIdCard(boolean has) {
        hasIdCard = has;
        qrLock.setVisible(!has);
        Tooltip.install(qrLock, new Tooltip("Upload your ID card on My profile to unlock"));
    }

    /** Opens the QR (Phase 5). Until the ID card is uploaded, explains why it is locked. */
    private void openQr() {
        Background.run(() -> ctx.profiles().requireReadyForQr(),
                p -> new QrDialog(window(), ctx.qr(), user, p.getFullName()).showAndWait(),
                e -> {
                    if (!profileNav.isSelected()) {
                        profileNav.setSelected(true);
                    }
                    Alerts.info(window(), "Upload your ID card first", e.getMessage());
                });
    }

    // ================================================================== main area

    private VBox content() {
        pageTitle.getStyleClass().add("page-title");
        pageSubtitle.getStyleClass().add("page-subtitle");
        VBox titles = new VBox(0, pageTitle, pageSubtitle);

        Button scan = new Button("Scan document", Icons.of(Icons.SCAN, 16));
        scan.setId("scan-document-button");
        scan.setOnAction(e -> scanDocument(null));
        scan.setTooltip(new Tooltip("Read a date from a certificate, policy or bill. You can also drop a file anywhere."));
        Button add = new Button("New chore", Icons.of(Icons.PLUS, 16));
        add.getStyleClass().add("primary");
        add.setId("new-chore-button");
        add.setOnAction(e -> addChore());
        Region grow = new Region();
        HBox.setHgrow(grow, Priority.ALWAYS);
        HBox header = new HBox(8, titles, grow, scan, add);
        header.setAlignment(Pos.BOTTOM_LEFT);

        HBox stats = new HBox(12,
                statCard(overdueCount, "Overdue", Icons.ALERT, "tile-red", ChoreFilter.OVERDUE),
                statCard(soonCount, "Due in " + DUE_SOON_DAYS + " days", Icons.CLOCK, "tile-orange", ChoreFilter.UPCOMING),
                statCard(activeCount, "Active", Icons.LIST, "tile-blue", ChoreFilter.ACTIVE),
                statCard(doneCount, "Completed", Icons.CHECK, "tile-green", ChoreFilter.COMPLETED));

        StackPane tableCard = rounded(buildTable());
        HBox.setHgrow(tableCard, Priority.ALWAYS);

        details.getStyleClass().add("details");
        ScrollPane detailsScroll = new ScrollPane(details);
        detailsScroll.setFitToWidth(true);
        detailsScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        StackPane detailsCard = rounded(detailsScroll);
        detailsCard.setPrefWidth(320);
        detailsCard.setMinWidth(300);

        HBox body = new HBox(14, tableCard, detailsCard);
        VBox.setVgrow(body, Priority.ALWAYS);

        VBox area = new VBox(header, stats, body);
        area.getStyleClass().add("content-area");
        return area;
    }

    /** Wraps a node in a card with rounded corners that also clip its content. */
    private static StackPane rounded(Node content) {
        StackPane card = new StackPane(content);
        card.getStyleClass().add("card");
        Rectangle clip = new Rectangle();
        clip.setArcWidth(16);
        clip.setArcHeight(16);
        clip.widthProperty().bind(card.widthProperty());
        clip.heightProperty().bind(card.heightProperty());
        card.setClip(clip);
        return card;
    }

    private HBox statCard(Label number, String text, String iconPath, String tint, ChoreFilter filter) {
        number.getStyleClass().add("stat-number");
        Label label = new Label(text);
        label.getStyleClass().add("stat-label");
        StackPane tile = new StackPane(Icons.of(iconPath, 17));
        tile.getStyleClass().addAll("tile", tint);
        HBox card = new HBox(tile, new VBox(-2, number, label));
        card.setAlignment(Pos.CENTER_LEFT);
        card.getStyleClass().addAll("card", "stat-card");
        card.setOnMouseClicked(e -> selectFilter(filter));
        HBox.setHgrow(card, Priority.ALWAYS);
        card.setMaxWidth(Double.MAX_VALUE);
        return card;
    }

    // ================================================================== chore table

    private TableView<Chore> buildTable() {
        TableColumn<Chore, Chore> check = new TableColumn<>("");
        check.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue()));
        check.setCellFactory(col -> new TableCell<>() {
            private final Button tick = new Button();

            {
                tick.getStyleClass().setAll("check");
                tick.setGraphic(Icons.of(Icons.CHECK, 12));
                tick.setOnAction(e -> {
                    Chore c = getItem();
                    if (c != null) {
                        setStatus(c, c.isCompleted() ? ChoreStatus.PENDING : ChoreStatus.COMPLETED);
                    }
                });
            }

            @Override
            protected void updateItem(Chore c, boolean empty) {
                super.updateItem(c, empty);
                if (empty || c == null) {
                    setGraphic(null);
                    return;
                }
                tick.getStyleClass().remove("done");
                if (c.isCompleted()) {
                    tick.getStyleClass().add("done");
                }
                tick.setTooltip(new Tooltip(c.isCompleted() ? "Mark as not done" : "Mark complete"));
                setGraphic(tick);
            }
        });
        check.setPrefWidth(46);
        check.setMinWidth(46);
        check.setMaxWidth(46);

        TableColumn<Chore, Chore> task = new TableColumn<>("Task");
        task.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue()));
        task.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(Chore c, boolean empty) {
                super.updateItem(c, empty);
                setGraphic(empty || c == null ? null : taskCell(c));
            }
        });
        task.setPrefWidth(340);

        TableColumn<Chore, Chore> due = new TableColumn<>("Due");
        due.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue()));
        due.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(Chore c, boolean empty) {
                super.updateItem(c, empty);
                if (empty || c == null) {
                    setGraphic(null);
                    return;
                }
                Label date = new Label(SHORT_DATE.format(c.getDueDate()));
                Label when = new Label(describeWhen(c));
                when.getStyleClass().addAll("when", whenClass(c));
                setGraphic(new VBox(1, date, when));
            }
        });
        due.setPrefWidth(140);

        TableColumn<Chore, Chore> status = new TableColumn<>("Status");
        status.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue()));
        status.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(Chore c, boolean empty) {
                super.updateItem(c, empty);
                setGraphic(empty || c == null ? null : statusPill(c.getStatus()));
            }
        });
        status.setPrefWidth(120);

        for (TableColumn<Chore, ?> col : List.of(check, task, due, status)) {
            col.setSortable(false);
            col.setReorderable(false);
        }
        table.getColumns().setAll(List.of(check, task, due, status));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.getSelectionModel().setSelectionMode(SelectionMode.SINGLE);
        table.setPlaceholder(emptyState(Icons.INBOX, "You're all caught up",
                "Add a chore, or drop a document here to scan it."));

        table.setRowFactory(tv -> {
            MenuItem edit = new MenuItem("Edit");
            edit.setOnAction(e -> editChore(selected()));
            MenuItem complete = new MenuItem("Mark complete");
            complete.setOnAction(e -> setStatus(selected(), ChoreStatus.COMPLETED));
            MenuItem delete = new MenuItem("Delete");
            delete.setOnAction(e -> deleteChore(selected()));
            ContextMenu menu = new ContextMenu(edit, complete, delete);
            TableRow<Chore> row = new TableRow<>() {
                @Override
                protected void updateItem(Chore c, boolean empty) {
                    super.updateItem(c, empty);
                    setContextMenu(empty || c == null ? null : menu);
                }
            };
            row.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2 && !row.isEmpty()) {
                    editChore(row.getItem());
                }
            });
            return row;
        });
        table.getSelectionModel().selectedItemProperty().addListener((obs, old, c) -> showDetails(c));
        return table;
    }

    private VBox taskCell(Chore c) {
        Label title = new Label(c.getTitle());
        title.getStyleClass().add("chore-title");
        if (c.isCompleted()) {
            title.getStyleClass().add("completed");
        }
        Circle dot = new Circle(4, Color.web(categoryColour(c.getCategory())));
        Label meta = new Label(c.getCategory());
        HBox metaRow = new HBox(6, dot, meta);
        if (c.getRecurrence() != Recurrence.NONE) {
            metaRow.getChildren().addAll(new Label("·"), Icons.of(Icons.REPEAT, 12), new Label(c.getRecurrence().label()));
        }
        int docs = docCounts.getOrDefault(c.getId(), 0);
        if (docs > 0) {
            metaRow.getChildren().addAll(new Label("·"), Icons.of(Icons.PAPERCLIP, 12), new Label(String.valueOf(docs)));
        }
        metaRow.setAlignment(Pos.CENTER_LEFT);
        metaRow.getStyleClass().add("chore-meta");
        metaRow.getChildren().stream().filter(n -> n instanceof Label)
                .forEach(n -> n.getStyleClass().add("chore-meta"));
        return new VBox(2, title, metaRow);
    }

    private static Label statusPill(ChoreStatus s) {
        Label pill = new Label(s.label());
        pill.getStyleClass().addAll("pill", switch (s) {
            case PENDING -> "pill-pending";
            case IN_PROGRESS -> "pill-progress";
            case COMPLETED -> "pill-done";
        });
        return pill;
    }

    private static String categoryColour(String category) {
        return CATEGORY_COLOURS[Math.floorMod(category.toLowerCase().hashCode(), CATEGORY_COLOURS.length)];
    }

    // ================================================================== details panel

    private void showDetails(Chore c) {
        details.getChildren().clear();
        if (c == null) {
            VBox empty = emptyState(Icons.FILE, "Nothing selected", "Pick a chore to see its details and documents.");
            empty.setPadding(new Insets(60, 0, 0, 0));
            details.getChildren().add(empty);
            return;
        }

        Label title = new Label(c.getTitle());
        title.getStyleClass().add("details-title");
        title.setWrapText(true);

        Label whenPill = new Label(c.isCompleted() ? "Completed" : describeWhen(c));
        whenPill.getStyleClass().addAll("pill", switch (whenClass(c)) {
            case "overdue" -> "pill-overdue";
            case "soon" -> "pill-soon";
            case "done" -> "pill-done";
            default -> "pill-neutral";
        });
        HBox pills = new HBox(6, whenPill);
        if (c.getRecurrence() != Recurrence.NONE) {
            Label repeat = new Label(c.getRecurrence().label());
            repeat.getStyleClass().addAll("pill", "pill-neutral");
            pills.getChildren().add(repeat);
        }

        VBox info = new VBox(6,
                infoRow("Due", LONG_DATE.format(c.getDueDate())),
                infoRow("Status", c.getStatus().label()),
                infoRow("Category", c.getCategory()));

        details.getChildren().addAll(title, pills, info);
        if (!c.getDescription().isBlank()) {
            Label notes = new Label(c.getDescription());
            notes.setWrapText(true);
            notes.getStyleClass().add("notes");
            notes.setMaxWidth(Double.MAX_VALUE);
            details.getChildren().add(notes);
        }

        Button main = c.isCompleted()
                ? new Button("Mark as not done", Icons.of(Icons.UNDO, 15))
                : new Button("Mark complete", Icons.of(Icons.CHECK, 15));
        main.getStyleClass().addAll(c.isCompleted() ? "wide" : "primary", "wide");
        main.setMaxWidth(Double.MAX_VALUE);
        main.setId("mark-complete-button");
        main.setOnAction(e -> setStatus(c, c.isCompleted() ? ChoreStatus.PENDING : ChoreStatus.COMPLETED));

        HBox secondary = new HBox(6);
        if (c.getStatus() == ChoreStatus.PENDING) {
            Button start = new Button("Start", Icons.of(Icons.PLAY, 13));
            start.setOnAction(e -> setStatus(c, ChoreStatus.IN_PROGRESS));
            secondary.getChildren().add(start);
        }
        Button edit = new Button("Edit", Icons.of(Icons.EDIT, 14));
        edit.setOnAction(e -> editChore(c));
        Button delete = new Button("Delete", Icons.of(Icons.TRASH, 14));
        delete.getStyleClass().add("danger");
        delete.setOnAction(e -> deleteChore(c));
        secondary.getChildren().addAll(edit, delete);
        secondary.getChildren().forEach(n -> HBox.setHgrow(n, Priority.ALWAYS));
        secondary.getChildren().forEach(n -> ((Button) n).setMaxWidth(Double.MAX_VALUE));

        Region divider = new Region();
        divider.getStyleClass().add("divider");
        Label docsTitle = new Label("Documents");
        docsTitle.getStyleClass().add("section-title");

        details.getChildren().addAll(main, secondary, divider, docsTitle);

        // The document list is filled in once it has loaded in the background.
        VBox docsBox = new VBox();
        DropZone attach = new DropZone(false, "Drop files to attach", "", p -> true, "",
                file -> attachFile(c, file));
        details.getChildren().addAll(docsBox, attach, checklistSection(c));
        Background.run(() -> documents.documentsFor(c), (List<Document> docs) -> {
            if (docs.isEmpty() || !c.equals(selected())) {
                return; // nothing to show, or the user already picked another chore
            }
            ListView<Document> list = new ListView<>();
            list.getItems().setAll(docs);
            list.getStyleClass().add("boxed-list");
            list.setFixedCellSize(50);
            list.setPrefHeight(Math.min(4, docs.size()) * 50 + 10);
            list.setCellFactory(lv -> new DocumentCell());
            docsBox.getChildren().setAll(list);
        }, e -> Alerts.error(window(), "Couldn't load the documents", e));
    }

    /** "Checklist": sub-tasks with tick boxes, a box to add a step, and a remove button per step. */
    private VBox checklistSection(Chore c) {
        Region divider = new Region();
        divider.getStyleClass().add("divider");
        Label title = new Label("Checklist");
        title.getStyleClass().add("section-title");
        VBox items = new VBox(4);
        items.setId("checklist-items");
        TextField add = new TextField();
        add.setPromptText("Add a step, then press Enter");
        add.setId("checklist-add");
        Runnable[] reload = new Runnable[1];
        reload[0] = () -> Background.run(() -> ctx.checklist().items(c.getId()), list -> {
            long done = list.stream().filter(com.lifeadmin.dao.SubtaskDao.Subtask::done).count();
            title.setText(list.isEmpty() ? "Checklist" : "Checklist  " + done + " of " + list.size());
            items.getChildren().clear();
            for (var s : list) {
                javafx.scene.control.CheckBox box = new javafx.scene.control.CheckBox(s.title());
                box.setSelected(s.done());
                box.setWrapText(true);
                box.setOnAction(e -> Background.run(() -> {
                    ctx.checklist().setDone(s.id(), box.isSelected());
                    return null;
                }, r -> reload[0].run(), err -> Alerts.error(window(), "Couldn't update the step", err)));
                Button remove = new Button(null, Icons.of(Icons.TRASH, 13));
                remove.getStyleClass().addAll("quiet", "danger");
                remove.setOnAction(e -> Background.run(() -> {
                    ctx.checklist().delete(s.id());
                    return null;
                }, r -> reload[0].run(), err -> Alerts.error(window(), "Couldn't remove the step", err)));
                Region grow = new Region();
                HBox.setHgrow(grow, Priority.ALWAYS);
                HBox row = new HBox(6, box, grow, remove);
                row.setAlignment(Pos.CENTER_LEFT);
                items.getChildren().add(row);
            }
        }, e -> { });
        add.setOnAction(e -> {
            String text = add.getText();
            Background.run(() -> {
                ctx.checklist().add(c.getId(), text);
                return null;
            }, r -> {
                add.clear();
                reload[0].run();
            }, err -> Alerts.warn(window(), "Couldn't add the step", err.getMessage()));
        });
        reload[0].run();
        return new VBox(8, divider, title, items, add);
    }

    private HBox infoRow(String key, String value) {
        Label k = new Label(key);
        k.getStyleClass().add("info-key");
        Label v = new Label(value);
        v.setWrapText(true);
        return new HBox(10, k, v);
    }

    /** A document in the details list: file icon, name, and open/remove buttons. */
    private class DocumentCell extends ListCell<Document> {
        DocumentCell() {
            setPrefWidth(0); // fit the list's width, so no sideways scrollbar
        }

        @Override
        protected void updateItem(Document d, boolean empty) {
            super.updateItem(d, empty);
            if (empty || d == null) {
                setGraphic(null);
                return;
            }
            Label name = new Label(d.getOriginalName());
            name.setMinWidth(0);
            Label sub = new Label(d.getType().label() + " · " + SHORT_DATE.format(d.getUploadedAt().toLocalDate()));
            sub.getStyleClass().addAll("muted", "small");
            sub.setMinWidth(0);
            VBox text = new VBox(0, name, sub);
            text.setMinWidth(0);
            text.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(text, Priority.ALWAYS);
            Region grow = new Region();
            Button open = new Button(null, Icons.of(Icons.OPEN, 14));
            open.getStyleClass().add("quiet");
            open.setTooltip(new Tooltip("Open"));
            open.setOnAction(e -> openDocument(d));
            Button remove = new Button(null, Icons.of(Icons.TRASH, 14));
            remove.getStyleClass().addAll("quiet", "danger");
            remove.setTooltip(new Tooltip("Remove"));
            remove.setOnAction(e -> removeDocument(d));
            HBox row = new HBox(8, Icons.of(Icons.FILE, 18), text, grow, open, remove);
            row.setAlignment(Pos.CENTER_LEFT);
            setOnMouseClicked(e -> {
                if (e.getClickCount() == 2) {
                    openDocument(d);
                }
            });
            setGraphic(row);
        }
    }

    private static VBox emptyState(String iconPath, String title, String body) {
        StackPane icon = new StackPane(Icons.of(iconPath, 40));
        icon.getStyleClass().add("empty-icon");
        Label t = new Label(title);
        t.getStyleClass().add("empty-title");
        Label b = new Label(body);
        b.getStyleClass().add("muted");
        b.setWrapText(true);
        b.setStyle("-fx-text-alignment: center;");
        VBox box = new VBox(8, icon, t, b);
        box.setAlignment(Pos.CENTER);
        box.setMaxWidth(260);
        return box;
    }

    // ================================================================== drop anywhere

    private StackPane buildDropOverlay() {
        dropMessage.getStyleClass().add("section-title");
        dropHint.getStyleClass().add("muted");
        VBox toast = new VBox(2, dropMessage, dropHint);
        HBox card = new HBox(12, Icons.of(Icons.UPLOAD, 26), toast);
        card.setAlignment(Pos.CENTER_LEFT);
        card.getStyleClass().add("drop-toast");
        card.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        dropOverlay.getChildren().add(card);
        dropOverlay.getStyleClass().add("drop-overlay");
        dropOverlay.setMouseTransparent(true);
        dropOverlay.setVisible(false);
        return dropOverlay;
    }

    /** Dropping an image or PDF anywhere on the window (outside the attach areas) opens the scan window with it. */
    private void installDropAnywhere() {
        addEventFilter(DragEvent.DRAG_OVER, e -> {
            Path file = DropZone.firstFile(e.getDragboard());
            boolean overZone = e.getPickResult() != null && DropZone.isInsideDropZone(e.getPickResult().getIntersectedNode());
            if (file == null || overZone) {
                dropOverlay.setVisible(false);
                return;
            }
            boolean scannable = DocumentImages.canScan(file);
            dropOverlay.getStyleClass().remove("bad");
            if (scannable) {
                dropMessage.setText("Drop to scan " + file.getFileName());
                dropHint.setText("LifeAdmin will read the date and create a chore.");
            } else {
                dropOverlay.getStyleClass().add("bad");
                dropMessage.setText("Only images and PDFs can be scanned");
                dropHint.setText("To keep another file, drop it on a chore's Documents area.");
            }
            dropOverlay.setVisible(true);
        });
        addEventHandler(DragEvent.DRAG_OVER, e -> {
            Path file = DropZone.firstFile(e.getDragboard());
            if (file != null && DocumentImages.canScan(file)) {
                e.acceptTransferModes(TransferMode.COPY);
            }
        });
        addEventHandler(DragEvent.DRAG_EXITED, e -> dropOverlay.setVisible(false));
        addEventHandler(DragEvent.DRAG_DROPPED, e -> {
            dropOverlay.setVisible(false);
            Path file = DropZone.firstFile(e.getDragboard());
            boolean ok = file != null && DocumentImages.canScan(file);
            e.setDropCompleted(ok);
            e.consume();
            if (ok) {
                // Open after the drop finishes so the drag source is not kept waiting.
                javafx.application.Platform.runLater(() -> scanDocument(file));
            }
        });
    }

    // ================================================================== data

    /** Reloads everything in the background, then updates the screen. */
    public void refresh() {
        ChoreFilter filter = currentFilter();
        String query = search.getText();
        long seq = ++refreshSeq;
        Background.run(() -> new Snapshot(chores.list(filter, query), chores.list(ChoreFilter.ALL, null),
                documents.documentCounts(), chores.categories(),
                ctx.profiles().myProfile().hasIdCard()), snap -> {
            if (seq == refreshSeq) { // ignore results overtaken by a newer refresh
                apply(snap, filter);
            }
        }, e -> Alerts.error(window(), "Couldn't load your chores", e));
    }

    private void apply(Snapshot snap, ChoreFilter filter) {
        Chore keep = selected();
        LocalDate today = chores.today();
        docCounts = snap.docCounts();
        categories = snap.categories();
        setHasIdCard(snap.hasIdCard());
        table.getItems().setAll(snap.shown());
        table.refresh();

        List<Chore> all = snap.all();
        for (ChoreFilter f : ChoreFilter.values()) {
            long n = all.stream().filter(c -> f.matches(c, today)).count();
            navCounts.get(f).setText(n == 0 ? "" : String.valueOf(n));
        }
        overdueCount.setText(String.valueOf(all.stream().filter(c -> c.isOverdue(today)).count()));
        soonCount.setText(String.valueOf(all.stream()
                .filter(c -> !c.isCompleted() && !c.isOverdue(today) && c.daysUntilDue(today) <= DUE_SOON_DAYS)
                .count()));
        activeCount.setText(String.valueOf(all.stream().filter(c -> !c.isCompleted()).count()));
        doneCount.setText(String.valueOf(all.stream().filter(Chore::isCompleted).count()));

        pageTitle.setText(filter == ChoreFilter.ALL ? "All chores" : filter.label());
        int shown = table.getItems().size();
        pageSubtitle.setText(TODAY.format(today) + "  ·  " + shown + (shown == 1 ? " chore" : " chores"));

        Chore wanted = selectAfterRefresh > 0
                ? table.getItems().stream().filter(c -> c.getId() == selectAfterRefresh).findFirst().orElse(null)
                : null;
        selectAfterRefresh = 0;
        if (wanted == null && keep != null && table.getItems().contains(keep)) {
            wanted = keep;
        }
        if (wanted != null) {
            table.getSelectionModel().select(wanted);
            showDetails(selected());
        } else {
            table.getSelectionModel().clearSelection();
            showDetails(null);
        }
    }

    /** The chore list being shown (the last one picked, while the profile page is open). */
    private ChoreFilter currentFilter() {
        return lastFilter;
    }

    private void selectFilter(ChoreFilter filter) {
        navButtons.get(filter).setSelected(true);
    }

    private String describeWhen(Chore c) {
        if (c.isCompleted()) {
            return "Done";
        }
        long days = c.daysUntilDue(chores.today());
        if (days < 0) {
            return "Overdue " + (-days) + (days == -1 ? " day" : " days");
        }
        if (days == 0) {
            return "Due today";
        }
        if (days == 1) {
            return "Tomorrow";
        }
        return "In " + days + " days";
    }

    private String whenClass(Chore c) {
        if (c.isCompleted()) {
            return "done";
        }
        long days = c.daysUntilDue(chores.today());
        if (days < 0) {
            return "overdue";
        }
        return days <= DUE_SOON_DAYS ? "soon" : "later";
    }

    private Chore selected() {
        return table.getSelectionModel().getSelectedItem();
    }

    // ================================================================== actions

    /**
     * Runs a change in the background, then refreshes the screen. Errors are
     * shown in a message box. {@code after} (optional) gets the result first.
     */
    private <T> void work(String errorTitle, Callable<T> task, Consumer<T> after) {
        Background.run(task, result -> {
            // Start reloading first, so the list is already up to date behind any message box.
            refresh();
            if (after != null) {
                after.accept(result);
            }
        }, e -> {
            Alerts.error(window(), errorTitle, e);
            refresh();
        });
    }

    private void addChore() {
        new ChoreDialog(window(), null, categories, chores.today()).showAndWait().ifPresent(r ->
                work("Couldn't add the chore", () -> {
                    Chore saved = chores.add(r.chore());
                    if (r.attachment() != null) {
                        documents.attach(saved, r.attachment(), DocumentType.OTHER, null, null);
                    }
                    return saved;
                }, saved -> selectAfterRefresh = saved.getId()));
    }

    private void editChore(Chore c) {
        if (c == null) {
            return;
        }
        new ChoreDialog(window(), c, categories, chores.today()).showAndWait().ifPresent(r ->
                work("Couldn't save the chore", () -> {
                    ChoreStatus wanted = r.chore().getStatus();
                    // Save field changes first, then apply the status change so that
                    // completing a repeating chore schedules its next occurrence.
                    r.chore().setStatus(r.previousStatus());
                    chores.update(r.chore());
                    return wanted != r.previousStatus() ? chores.changeStatus(r.chore(), wanted) : Optional.<Chore>empty();
                }, this::announceNext));
    }

    private void setStatus(Chore c, ChoreStatus status) {
        if (c == null) {
            return;
        }
        work("Couldn't update the chore", () -> chores.changeStatus(c, status), this::announceNext);
    }

    private void announceNext(Optional<Chore> next) {
        next.ifPresent(n -> Alerts.info(window(), "Next one scheduled",
                "\"" + n.getTitle() + "\" repeats " + n.getRecurrence().label().toLowerCase()
                + ", so the next one is due on " + SHORT_DATE.format(n.getDueDate()) + "."));
    }

    private void deleteChore(Chore c) {
        if (c == null) {
            return;
        }
        if (Alerts.confirm(window(), "Delete this chore?",
                "\"" + c.getTitle() + "\" and its attached documents will be deleted. This can't be undone.")) {
            work("Couldn't delete the chore", () -> {
                documents.deleteChoreWithDocuments(c);
                return null;
            }, null);
        }
    }

    private void scanDocument(Path file) {
        new ScanDocumentDialog(window(), documents, file).showAndWait().ifPresent(req ->
                work("Couldn't create the chore", () -> documents.createChoreFromDocument(req.file(), req.type(),
                        req.title(), req.documentDate(), req.recurrence(), req.ocrText()), created -> {
                    selectAfterRefresh = created.getId();
                    Alerts.info(window(), "Chore created",
                            "\"" + created.getTitle() + "\" is due on " + SHORT_DATE.format(created.getDueDate())
                            + ". The document is saved with it.");
                }));
    }

    private void attachFile(Chore c, Path file) {
        work("Couldn't attach the file", () -> documents.attach(c, file, DocumentType.OTHER, null, null), null);
    }

    private void openDocument(Document d) {
        if (!d.getStoredPath().toFile().exists()) {
            Alerts.warn(window(), "File missing", "The saved copy of this document is missing:\n" + d.getStoredPath());
            return;
        }
        hostServices.showDocument(d.getStoredPath().toUri().toString());
    }

    private void removeDocument(Document d) {
        if (Alerts.confirm(window(), "Remove this document?", "\"" + d.getOriginalName() + "\" will be removed from LifeAdmin.")) {
            work("Couldn't remove the document", () -> {
                documents.remove(d);
                return null;
            }, null);
        }
    }

    private Window window() {
        return getScene() == null ? null : getScene().getWindow();
    }
}
