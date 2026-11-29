package com.lifeadmin;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import java.io.File;
import java.io.IOException;
import java.nio.file.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class ChoreApp extends Application {
    private ChoreDAO dao = new ChoreDAO();
    private UserDAO userDAO = new UserDAO();
    private DocumentDAO documentDAO = new DocumentDAO();
    private DocumentScanner documentScanner = new DocumentScanner();
    private VBox choreListBox = new VBox(8);
    private VBox documentListBox = new VBox(8);
    private BorderPane mainLayout = new BorderPane();
    private Stage primaryStage;
    private volatile User currentUser;
    private ScheduledExecutorService reminderExecutor;

    private static final String APP_STORAGE_DIR = System.getProperty("user.home") + File.separator + "LifeAdminDocuments";

    private static final String BG = "-fx-background-color: #f5f3f1;";
    private static final String CARD = "-fx-background-color: white; -fx-background-radius: 12; -fx-border-color: #e9e3df; -fx-border-radius: 12;";
    private static final String CARD_DUE_SOON = "-fx-background-color: #fffaf0; -fx-background-radius: 12; -fx-border-color: #e6b56b; -fx-border-radius: 12;";
    private static final String PRIMARY_BTN = "-fx-background-color: #a95635; -fx-text-fill: white; -fx-font-weight: bold; -fx-background-radius: 8; -fx-padding: 9 18; -fx-cursor: hand;";
    private static final String SECONDARY_BTN = "-fx-background-color: #f1ece8; -fx-text-fill: #55443d; -fx-background-radius: 8; -fx-padding: 9 18; -fx-cursor: hand;";
    private static final String DONE_BTN = "-fx-background-color: #28745b; -fx-text-fill: white; -fx-background-radius: 8; -fx-padding: 7 12; -fx-cursor: hand;";
    private static final String DELETE_BTN = "-fx-background-color: #fbefed; -fx-text-fill: #a34237; -fx-background-radius: 8; -fx-padding: 7 12; -fx-cursor: hand;";
    private static final String NAV_BTN = "-fx-background-color: transparent; -fx-text-fill: #e7d9d2; -fx-font-size: 14; -fx-alignment: CENTER_LEFT; -fx-max-width: infinity; -fx-padding: 11 14; -fx-cursor: hand;";
    private static final String NAV_BTN_ACTIVE = "-fx-background-color: #a95635; -fx-text-fill: white; -fx-font-size: 14; -fx-background-radius: 8; -fx-alignment: CENTER_LEFT; -fx-max-width: infinity; -fx-padding: 11 14; -fx-cursor: hand;";
    private String choreFilter = "Overview";
    private VBox dashboardContent;

    @Override
    public void start(Stage stage) {
        this.primaryStage = stage;
        stage.setOnCloseRequest(event -> stopReminderPolling());
        new File(APP_STORAGE_DIR).mkdirs();
        Database.createTable();
        userDAO.createUserTable();
        documentDAO.createTable();
        showLoginScreen(stage);
    }

    private void showLoginScreen(Stage stage) {
        Label heading = new Label("LIFEADMIN");
        heading.setFont(Font.font("Segoe UI", FontWeight.BOLD, 16));
        heading.setTextFill(Color.web("#49372f"));
        Label welcome = new Label("Welcome back.");
        welcome.setFont(Font.font("Segoe UI", FontWeight.BOLD, 20));

        Label subheading = new Label("Keep the small things from becoming big things.");
        subheading.setStyle("-fx-text-fill: #6b7280;");

        TextField usernameField = new TextField();
        usernameField.setPromptText("Username");
        usernameField.setMaxWidth(280);

        PasswordField passwordField = new PasswordField();
        passwordField.setPromptText("Password");
        passwordField.setMaxWidth(280);

        Button loginButton = new Button("Sign in");
        loginButton.setStyle(PRIMARY_BTN);
        Button registerButton = new Button("Create a student account");
        registerButton.setStyle(SECONDARY_BTN);

        Label statusLabel = new Label();

        loginButton.setOnAction(e -> {
            User user = userDAO.login(usernameField.getText(), passwordField.getText());
            if (user != null) {
                currentUser = user;
                showDashboard(stage);
            } else {
                statusLabel.setStyle("-fx-text-fill: #dc2626;");
                statusLabel.setText("Invalid username or password.");
            }
        });

        registerButton.setOnAction(e -> {
            boolean success = userDAO.register(usernameField.getText(), passwordField.getText());
            statusLabel.setStyle(success ? "-fx-text-fill: #10b981;" : "-fx-text-fill: #dc2626;");
            statusLabel.setText(success ? "Account created. Sign in to continue." : "That username is already in use.");
        });

        VBox buttonRow = new VBox(10, loginButton, registerButton);
        loginButton.setMaxWidth(Double.MAX_VALUE);
        registerButton.setMaxWidth(Double.MAX_VALUE);
        buttonRow.setAlignment(Pos.CENTER_LEFT);

        VBox loginCard = new VBox(16, heading, welcome, subheading, usernameField, passwordField, buttonRow, statusLabel);
        loginCard.setPadding(new Insets(40));
        loginCard.setAlignment(Pos.CENTER_LEFT);
        loginCard.setPrefWidth(520);
        loginCard.setMinWidth(420);
        loginCard.setMaxWidth(520);
        loginCard.setMaxHeight(560);
        usernameField.setMaxWidth(Double.MAX_VALUE);
        passwordField.setMaxWidth(Double.MAX_VALUE);
        loginCard.setStyle(CARD);

        StackPane root = new StackPane(loginCard);
        StackPane.setAlignment(loginCard, Pos.CENTER);
        root.setStyle(BG);
        stage.setScene(new Scene(root));
        stage.setMaximized(true);
        stage.setTitle("LifeAdmin - Login");
        stage.show();
    }

    private void showDashboard(Stage stage) {
        startReminderPolling();
        Label brand = new Label("LifeAdmin");
        brand.setFont(Font.font("Segoe UI", FontWeight.BOLD, 16));
        brand.setStyle("-fx-text-fill: white;");
        Label tagline = new Label("A considered place for the details that keep life moving.");
        tagline.setStyle("-fx-text-fill: #f3e8e2;");
        Button signOut = new Button("Sign out");
        signOut.setStyle(SECONDARY_BTN);
        signOut.setOnAction(e -> { currentUser = null; showLoginScreen(primaryStage); });
        VBox brandBox = new VBox(6, brand, tagline);
        HBox header = new HBox(brandBox, spacer(), signOut);
        header.setAlignment(Pos.CENTER_LEFT);
        header.setPadding(new Insets(18, 28, 18, 28));
        header.setStyle("-fx-background-color: #70452f; -fx-background-radius: 0 0 18 18;");

        VBox side = new VBox(8);
        side.setPadding(new Insets(28, 16, 20, 16));
        side.setPrefWidth(205);
        side.setStyle("-fx-background-color: #30221d;");
        Label section = new Label("PERSONAL ADMIN");
        section.setStyle("-fx-text-fill: #c8b9b1; -fx-font-size: 11; -fx-padding: 0 12 10 12;");
        side.getChildren().add(section);
        String[] pages = {"Overview", "Due soon", "Overdue", "Completed", "New obligation", "Documents"};
        for (String page : pages) {
            Button item = new Button((page.equals("New obligation") ? "+   " : page.equals("Documents") ? "DOC   " : "   ") + page);
            item.setMaxWidth(Double.MAX_VALUE);
            item.setStyle(page.equals("Overview") ? NAV_BTN_ACTIVE : NAV_BTN);
            item.setOnAction(e -> {
                for (javafx.scene.Node node : side.getChildren()) if (node instanceof Button) ((Button) node).setStyle(NAV_BTN);
                item.setStyle(NAV_BTN_ACTIVE);
                if (page.equals("Documents")) mainLayout.setCenter(buildDocumentsView());
                else if (page.equals("New obligation")) showNewObligationDialog();
                else { choreFilter = page; mainLayout.setCenter(buildChoresView()); }
            });
            side.getChildren().add(item);
        }
        mainLayout.setTop(header);
        mainLayout.setLeft(side);
        mainLayout.setStyle(BG);
        choreFilter = "Overview";
        mainLayout.setCenter(buildChoresView());

        stage.setScene(new Scene(mainLayout));
        stage.setMaximized(true);
        stage.setTitle("LifeAdmin");
    }

    private Region spacer() {
        Region r = new Region();
        HBox.setHgrow(r, Priority.ALWAYS);
        return r;
    }

    private ScrollPane buildChoresView() {
        List<Chore> all = dao.getAllChores(currentUser.getId());
        LocalDate today = LocalDate.now();
        long open = all.stream().filter(c -> !c.isDone()).count();
        long upcoming = all.stream().filter(c -> !c.isDone() && !c.getDueDate().isBefore(today) && !c.getDueDate().isAfter(today.plusDays(30))).count();
        long overdue = all.stream().filter(c -> !c.isDone() && c.getDueDate().isBefore(today)).count();
        HBox stats = new HBox(12, statCard("OPEN", open, "things to act on", "#f1ece8"), statCard("NEXT 30 DAYS", upcoming, "approaching", "#faf2e5"), statCard("OVERDUE", overdue, "needs attention", "#f8e9e6"));
        Label heading = new Label(choreFilter.equals("Overview") ? "Personal admin" : choreFilter);
        heading.setFont(Font.font("Segoe UI", FontWeight.BOLD, 24));
        heading.setTextFill(Color.web("#49372f"));
        Label alert = new Label(overdue > 0 ? "!  You have " + overdue + " overdue obligations that need attention." : "");
        alert.setStyle("-fx-text-fill: #874b3d; -fx-font-weight: bold;");
        Button add = new Button("+ New obligation"); add.setStyle(PRIMARY_BTN); add.setOnAction(e -> showNewObligationDialog());
        HBox titleRow = new HBox(heading, spacer(), add); titleRow.setAlignment(Pos.CENTER_LEFT);
        refreshChoreList();
        dashboardContent = new VBox(16, titleRow, stats, alert, choreListBox);
        dashboardContent.setPadding(new Insets(26));
        dashboardContent.setStyle(BG);

        ScrollPane scroll = new ScrollPane(dashboardContent);
        scroll.setFitToWidth(true);
        scroll.setStyle("-fx-background-color: transparent; -fx-background: transparent;");
        return scroll;
    }

    private VBox statCard(String label, long value, String caption, String color) {
        Label name = new Label(label); name.setStyle("-fx-text-fill: #766a63; -fx-font-size: 11;");
        Label count = new Label(Long.toString(value)); count.setFont(Font.font("Segoe UI", FontWeight.BOLD, 24));
        Label note = new Label(caption); note.setStyle("-fx-text-fill: #6f625b;");
        VBox card = new VBox(7, name, count, note); card.setPadding(new Insets(16)); card.setPrefWidth(180);
        card.setStyle("-fx-background-color: " + color + "; -fx-background-radius: 12;"); return card;
    }

    private void refreshChoreList() {
        choreListBox.getChildren().clear();
        List<Chore> chores = dao.getAllChores(currentUser.getId());
        LocalDate today = LocalDate.now();
        chores.removeIf(c -> switch (choreFilter) {
            case "Due soon" -> c.isDone() || c.getDueDate().isBefore(today) || c.getDueDate().isAfter(today.plusDays(30));
            case "Overdue" -> c.isDone() || !c.getDueDate().isBefore(today);
            case "Completed" -> !c.isDone();
            default -> false;
        });
        GridPane table = new GridPane();
        String[] headers = {"OBLIGATION", "CATEGORY", "DUE DATE", "REPEATS", "STATUS", "ACTIONS"};
        double[] widths = {25, 15, 16, 16, 13, 15};
        for (int i=0;i<headers.length;i++) {
            Label h = new Label(headers[i]); h.setStyle("-fx-font-size: 10; -fx-font-weight: bold; -fx-text-fill: #51443e;"); h.setMaxWidth(Double.MAX_VALUE); h.setAlignment(Pos.CENTER_LEFT); h.setPadding(new Insets(11, 8, 11, 8));
            table.add(h, i, 0); ColumnConstraints cc = new ColumnConstraints(); cc.setPercentWidth(widths[i]); cc.setHgrow(Priority.ALWAYS); table.getColumnConstraints().add(cc);
        }
        int rowIndex = 1;
        for (Chore c : chores) {
            String[] cells = {c.getTitle(), c.getCategory(), c.getDueDate().toString(), (c.getRecurrence()==null || c.getRecurrence().equals("none")) ? "Does not repeat" : "Every " + c.getRecurrence(), c.isDone() ? "Completed" : c.getDueDate().isBefore(today) ? "Overdue" : "Open"};
            for(int i=0;i<cells.length;i++) { Label cell = new Label(cells[i]); cell.setWrapText(true); cell.setMaxWidth(Double.MAX_VALUE); cell.setPadding(new Insets(10,8,10,8)); cell.setStyle(i==5 && "Overdue".equals(cells[i]) ? "-fx-text-fill: #a34237; -fx-font-weight: bold; -fx-border-color: #eee8e4; -fx-border-width: 0 0 1 0;" : "-fx-text-fill: #423832; -fx-border-color: #eee8e4; -fx-border-width: 0 0 1 0;"); table.add(cell,i,rowIndex); }
            HBox actions = new HBox(5);
            Button checklist = new Button("Steps");
            checklist.setStyle(SECONDARY_BTN);
            checklist.setOnAction(e -> showChecklistDialog(c));
            actions.getChildren().add(checklist);
            if (!c.isDone()) { Button done = new Button("Complete"); done.setStyle(DONE_BTN); done.setOnAction(e -> { dao.completeChore(c.getId()); mainLayout.setCenter(buildChoresView()); }); actions.getChildren().add(done); }
            Button delete = new Button("Delete"); delete.setStyle(DELETE_BTN); delete.setOnAction(e -> { dao.deleteChore(c.getId()); mainLayout.setCenter(buildChoresView()); }); actions.getChildren().add(delete);
            table.add(actions,5,rowIndex++);
        }
        table.setStyle("-fx-background-color: white; -fx-background-radius: 12; -fx-border-color: #e8e1dc; -fx-border-radius: 12;");
        if (chores.isEmpty()) { Label empty = new Label("No obligations yet. Add one to get started."); empty.setStyle("-fx-text-fill: #82766f; -fx-padding: 24;"); choreListBox.getChildren().add(empty); }
        else choreListBox.getChildren().add(table);
    }

    private void showChecklistDialog(Chore chore) {
        VBox taskList = new VBox(8);
        TextField taskTitle = new TextField();
        taskTitle.setPromptText("e.g. Collect required documents");
        Button addTask = new Button("Add step");
        addTask.setStyle(PRIMARY_BTN);

        Runnable refreshTasks = () -> {
            taskList.getChildren().clear();
            List<ChoreSubtask> subtasks = dao.getSubtasks(chore.getId());
            if (subtasks.isEmpty()) {
                taskList.getChildren().add(new Label("No steps yet. Add a step above."));
            }
            for (ChoreSubtask subtask : subtasks) {
                CheckBox complete = new CheckBox(subtask.getTitle());
                complete.setSelected(subtask.isDone());
                complete.setOnAction(event ->
                        dao.setSubtaskDone(subtask.getId(), chore.getId(), complete.isSelected()));
                Button delete = new Button("Remove");
                delete.setStyle(DELETE_BTN);
                delete.setOnAction(event -> {
                    dao.deleteSubtask(subtask.getId(), chore.getId());
                    taskList.getChildren().remove(delete.getParent());
                });
                HBox row = new HBox(10, complete, spacer(), delete);
                row.setAlignment(Pos.CENTER_LEFT);
                taskList.getChildren().add(row);
            }
        };
        addTask.setOnAction(event -> {
            String title = taskTitle.getText().trim();
            if (title.isEmpty()) {
                new Alert(Alert.AlertType.WARNING, "Enter a step before adding it.", ButtonType.OK).showAndWait();
                return;
            }
            dao.addSubtask(chore.getId(), title);
            taskTitle.clear();
            refreshTasks.run();
        });

        refreshTasks.run();
        HBox addRow = new HBox(8, taskTitle, addTask);
        HBox.setHgrow(taskTitle, Priority.ALWAYS);
        VBox content = new VBox(12, new Label(chore.getTitle()), addRow, taskList);
        content.setPadding(new Insets(8));

        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.initOwner(primaryStage);
        dialog.setTitle("Checklist");
        dialog.setHeaderText("Steps for this obligation");
        dialog.getDialogPane().setContent(content);
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        dialog.showAndWait();
    }

    private void showNewObligationDialog() {
        TextField name = new TextField(); name.setPromptText("e.g. Renew driving licence");
        ComboBox<String> category = new ComboBox<>(); category.getItems().addAll("Education", "Fees", "ID & documents", "Health", "Home", "Travel", "Finance", "Other"); category.setValue("Other");
        DatePicker due = new DatePicker(LocalDate.now());
        ComboBox<String> repeat = new ComboBox<>(); repeat.getItems().addAll("Does not repeat", "Weekly", "Monthly", "Yearly"); repeat.setValue("Does not repeat");
        CheckBox remind30 = new CheckBox("30 days before");
        CheckBox remind7 = new CheckBox("7 days before");
        CheckBox remind1 = new CheckBox("1 day before");
        remind30.setSelected(true);
        remind7.setSelected(true);
        remind1.setSelected(true);
        FlowPane reminderOptions = new FlowPane(12, 8, remind30, remind7, remind1);
        GridPane fields = new GridPane(); fields.setHgap(14); fields.setVgap(12); fields.setPadding(new Insets(8,0,8,0));
        fields.addRow(0,new Label("Name"),name); fields.addRow(1,new Label("Category"),category); fields.addRow(2,new Label("Due date"),due); fields.addRow(3,new Label("Repeat"),repeat); fields.addRow(4,new Label("Remind me"),reminderOptions); name.setPrefWidth(340);
        Dialog<ButtonType> dialog = new Dialog<>(); dialog.initOwner(primaryStage); dialog.setTitle("New obligation"); dialog.setHeaderText("Build a reminder that works for you"); dialog.getDialogPane().setContent(fields); dialog.getDialogPane().getButtonTypes().addAll(new ButtonType("Add obligation",ButtonBar.ButtonData.OK_DONE),ButtonType.CANCEL);
        dialog.showAndWait().ifPresent(choice -> { if(choice.getButtonData()==ButtonBar.ButtonData.OK_DONE) { if(name.getText().trim().isEmpty() || due.getValue()==null) { new Alert(Alert.AlertType.WARNING,"Enter a name and due date.",ButtonType.OK).showAndWait(); return; } String recur = switch(repeat.getValue()) { case "Weekly" -> "weekly"; case "Monthly" -> "monthly"; case "Yearly" -> "yearly"; default -> "none"; }; List<Integer> reminderDays = new ArrayList<>(); if (remind30.isSelected()) reminderDays.add(30); if (remind7.isSelected()) reminderDays.add(7); if (remind1.isSelected()) reminderDays.add(1); dao.addChore(new Chore(0,name.getText().trim(),due.getValue(),category.getValue(),false,currentUser.getId(),recur,reminderDays,due.getValue()),null); choreFilter="Overview"; mainLayout.setCenter(buildChoresView()); } });
    }

    private void startReminderPolling() {
        if (reminderExecutor == null || reminderExecutor.isShutdown()) {
            reminderExecutor = Executors.newSingleThreadScheduledExecutor(runnable -> {
                Thread thread = new Thread(runnable, "lifeadmin-reminder-check");
                thread.setDaemon(true);
                return thread;
            });
            reminderExecutor.scheduleAtFixedRate(this::checkForReminders, 0, 1, TimeUnit.MINUTES);
        }
    }

    private void stopReminderPolling() {
        if (reminderExecutor != null) reminderExecutor.shutdownNow();
    }

    private void checkForReminders() {
        User user = currentUser;
        if (user == null) return;
        List<ChoreReminder> pending = dao.getPendingReminders(user.getId(), LocalDate.now());
        if (pending.isEmpty()) return;

        Platform.runLater(() -> {
            User activeUser = currentUser;
            if (activeUser == null || activeUser.getId() != user.getId()) return;
            Map<Integer, ChoreReminder> delivered = new LinkedHashMap<>();
            for (ChoreReminder reminder : pending) {
                if (dao.recordReminderDelivered(reminder.getChoreId(), reminder.getDaysBefore())) {
                    delivered.putIfAbsent(reminder.getChoreId(), reminder);
                }
            }
            if (delivered.isEmpty()) return;

            StringBuilder message = new StringBuilder();
            LocalDate today = LocalDate.now();
            for (ChoreReminder reminder : delivered.values()) {
                if (message.length() > 0) message.append(System.lineSeparator());
                message.append("• ").append(reminder.getTitle()).append(" — due ");
                if (reminder.getDueDate().isBefore(today)) message.append("overdue (").append(reminder.getDueDate()).append(')');
                else if (reminder.getDueDate().equals(today)) message.append("today");
                else message.append("in ").append(java.time.temporal.ChronoUnit.DAYS.between(today, reminder.getDueDate())).append(" days");
            }
            Alert alert = new Alert(Alert.AlertType.INFORMATION, message.toString(), ButtonType.OK);
            alert.setTitle("LifeAdmin reminders");
            alert.setHeaderText("Obligations to take care of");
            alert.show();
        });
    }
    private ScrollPane buildDocumentsView() {
        Label titleFieldLabel = new Label("Document title:");
        TextField titleField = new TextField();
        titleField.setPromptText("e.g. Driving Licence");
        titleField.setPrefWidth(220);

        ComboBox<String> typeBox = new ComboBox<>();
        typeBox.getItems().addAll("Driving Licence", "Passport", "College ID Card", "National ID Card",
                "Visa / Residence Permit", "Vehicle Registration", "Credit Card", "Insurance",
                "Loan / EMI", "Academic Certificate", "Membership Card", "Other");
        typeBox.setValue("Other");

        Button chooseFileButton = new Button("Choose File");
        chooseFileButton.setStyle(SECONDARY_BTN);
        Label fileLabel = new Label("No file selected");
        fileLabel.setStyle("-fx-text-fill: #6b7280;");

        File[] selected = new File[1];

        Button scanImageButton = new Button("Scan an image");
        scanImageButton.setStyle(PRIMARY_BTN);
        scanImageButton.setOnAction(e -> {
            FileChooser chooser = new FileChooser();
            chooser.setTitle("Choose an image to scan");
            chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Images", "*.png", "*.jpg", "*.jpeg", "*.tif", "*.tiff"));
            File image = chooser.showOpenDialog(primaryStage);
            if (image == null) return;
            String title = titleField.getText().trim();
            if (title.isEmpty()) title = image.getName();
            scanDocument(new Document(0, title, image.getAbsolutePath(), LocalDate.now().toString(), typeBox.getValue()), scanImageButton);
        });

        chooseFileButton.setOnAction(e -> {
            FileChooser fileChooser = new FileChooser();
            fileChooser.setTitle("Select a document to upload");
            fileChooser.getExtensionFilters().addAll(
                    new FileChooser.ExtensionFilter("Documents", "*.pdf", "*.doc", "*.docx", "*.txt", "*.jpg", "*.jpeg", "*.png"),
                    new FileChooser.ExtensionFilter("All Files", "*.*")
            );
            File file = fileChooser.showOpenDialog(primaryStage);
            if (file != null) {
                selected[0] = file;
                fileLabel.setText(file.getName());
            }
        });

        Button uploadButton = new Button("Upload");
        uploadButton.setStyle(PRIMARY_BTN);
        uploadButton.setOnAction(e -> {
            if (selected[0] != null && !titleField.getText().isEmpty()) {
                try {
                    String newFileName = System.currentTimeMillis() + "_" + selected[0].getName();
                    Path destination = Paths.get(APP_STORAGE_DIR, newFileName);
                    Files.copy(selected[0].toPath(), destination, StandardCopyOption.REPLACE_EXISTING);
                    documentDAO.addDocument(titleField.getText(), destination.toString(), typeBox.getValue(), currentUser.getId());
                    titleField.clear();
                    typeBox.setValue("Other");
                    fileLabel.setText("No file selected");
                    selected[0] = null;
                    refreshDocumentList();
                } catch (IOException ex) {
                    fileLabel.setText("Upload failed: " + ex.getMessage());
                }
            }
        });

        FlowPane form = new FlowPane(8, 10, titleFieldLabel, titleField, new Label("Type:"), typeBox, chooseFileButton, fileLabel, uploadButton, scanImageButton);
        form.setAlignment(Pos.CENTER_LEFT);
        form.setPadding(new Insets(16));
        form.setStyle(CARD);

        Label listHeading = new Label("Your Documents");
        listHeading.setFont(Font.font("Segoe UI", FontWeight.BOLD, 18));
        Label scanHint = new Label("Scan a JPG, PNG, or TIFF image to read its text and find a possible expiry or payment date. Review every suggestion before creating a reminder. Tesseract OCR must be installed and available on your PATH.");
        scanHint.setWrapText(true);
        scanHint.setStyle("-fx-text-fill: #6b7280;");

        refreshDocumentList();

        VBox content = new VBox(16, form, listHeading, scanHint, documentListBox);
        content.setPadding(new Insets(24));

        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.setStyle("-fx-background-color: transparent; -fx-background: transparent;");
        return scroll;
    }

    private void refreshDocumentList() {
        documentListBox.getChildren().clear();
        List<Document> docs = documentDAO.getAllDocuments(currentUser.getId());
        if (docs.isEmpty()) {
            Label empty = new Label("No documents uploaded yet.");
            empty.setStyle("-fx-text-fill: #9ca3af;");
            documentListBox.getChildren().add(empty);
            return;
        }
        for (Document d : docs) {
            Label title = new Label(d.getTitle());
            title.setFont(Font.font("Segoe UI", FontWeight.BOLD, 14));
            title.setTextFill(Color.web("#0f766e"));

            Label details = new Label(d.getDocumentType() + " | Uploaded " + d.getUploadDate());
            details.setStyle("-fx-text-fill: #374151;");

            VBox textBox = new VBox(2, title, details);
            HBox.setHgrow(textBox, Priority.ALWAYS);

            Button openButton = new Button("Open");
            openButton.setStyle(SECONDARY_BTN);
            openButton.setOnAction(e -> {
                File file = new File(d.getFilePath());
                if (!file.exists()) {
                    title.setText(title.getText() + " (file missing)");
                    return;
                }
                try {
                    if (java.awt.Desktop.isDesktopSupported()) {
                        java.awt.Desktop.getDesktop().open(file);
                    } else {
                        title.setText(title.getText() + " (opening not supported on this system)");
                    }
                } catch (IOException | IllegalArgumentException ex) {
                    title.setText(title.getText() + " (couldn't open file)");
                }
            });

            Button scanButton = new Button("Scan Text");
            scanButton.setStyle(SECONDARY_BTN);
            String fileName = d.getFilePath().toLowerCase(Locale.ROOT);
            boolean scanSupported = fileName.endsWith(".png") || fileName.endsWith(".jpg")
                    || fileName.endsWith(".jpeg") || fileName.endsWith(".tif") || fileName.endsWith(".tiff");
            scanButton.setDisable(!scanSupported);
            scanButton.setOnAction(e -> {
                Alert consent = new Alert(Alert.AlertType.CONFIRMATION);
                consent.setTitle("Scan document?");
                consent.setHeaderText("Scan " + d.getTitle() + " for a date?");
                consent.setContentText("The image will be processed by Tesseract on this computer. No chore is created unless you confirm it afterward.");
                if (consent.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK) scanDocument(d, scanButton);
            });

            Button deleteButton = new Button("Delete");
            deleteButton.setStyle(DELETE_BTN);
            deleteButton.setOnAction(e -> {
                documentDAO.deleteDocument(d.getId());
                new File(d.getFilePath()).delete();
                refreshDocumentList();
            });

            HBox row = new HBox(16, textBox, scanButton, openButton, deleteButton);
            row.setAlignment(Pos.CENTER_LEFT);
            row.setPadding(new Insets(14));
            row.setStyle(CARD);
            documentListBox.getChildren().add(row);
        }
    }

    private void scanDocument(Document document, Button scanButton) {
        String idleLabel = scanButton.getText();
        scanButton.setDisable(true);
        scanButton.setText("Scanning...");
        Task<String> scanTask = new Task<String>() {
            @Override
            protected String call() throws Exception {
                return documentScanner.scan(Paths.get(document.getFilePath()));
            }
        };
        scanTask.setOnSucceeded(event -> {
            scanButton.setDisable(false);
            scanButton.setText(idleLabel);
            String recognized = scanTask.getValue();
            java.util.Optional<LocalDate> suggestion = documentScanner.findRelevantDate(recognized, document.getDocumentType());
            DatePicker datePicker = new DatePicker(suggestion.orElse(null));
            datePicker.setMaxWidth(Double.MAX_VALUE);
            TextField choreTitle = new TextField(defaultChoreTitle(document.getDocumentType(), document.getTitle()));
            String displayText = document.getDocumentType().equals("Credit Card")
                    ? documentScanner.redactCardNumbers(recognized) : recognized;
            TextArea recognizedText = new TextArea(displayText.isEmpty()
                    ? "No text was recognized in this document." : displayText);
            recognizedText.setEditable(false);
            recognizedText.setWrapText(true);
            recognizedText.setPrefRowCount(10);
            recognizedText.setPrefHeight(230);
            Label heading = new Label("Review your reminder");
            heading.setFont(Font.font("Segoe UI", FontWeight.BOLD, 20));
            heading.setStyle("-fx-text-fill: #49372f;");
            Label intro = new Label("Check the detected date and reminder details before saving.");
            intro.setStyle("-fx-text-fill: #6b7280;");
            Label suggestionLabel = new Label(suggestion.isPresent()
                    ? "DATE TO CONFIRM" : "DATE NOT DETECTED — YOU CAN ENTER IT");
            suggestionLabel.setStyle("-fx-font-size: 11px; -fx-font-weight: bold; -fx-text-fill: #6b554a;");
            Label choreLabel = new Label("REMINDER NAME");
            choreLabel.setStyle("-fx-font-size: 11px; -fx-font-weight: bold; -fx-text-fill: #6b554a;");
            Label textHeading = new Label("Text read from document");
            textHeading.setFont(Font.font("Segoe UI", FontWeight.BOLD, 13));
            Label privacyHint = new Label(document.getDocumentType().equals("Credit Card")
                    ? "OCR can misread dates. Card numbers are hidden here; verify the date before saving."
                    : "OCR can misread dates. Verify the date and reminder name before saving.");
            privacyHint.setWrapText(true);
            privacyHint.setStyle("-fx-text-fill: #6b7280; -fx-font-size: 11px;");
            VBox details = new VBox(8, suggestionLabel, datePicker, choreLabel, choreTitle);
            details.setPadding(new Insets(16));
            details.setStyle("-fx-background-color: #faf7f5; -fx-background-radius: 10; -fx-border-color: #eee5df; -fx-border-radius: 10;");
            VBox ocrSection = new VBox(8, textHeading, recognizedText, privacyHint);
            VBox review = new VBox(14, heading, intro, details, ocrSection);
            review.setPadding(new Insets(4));
            Dialog<ButtonType> dialog = new Dialog<>();
            dialog.setTitle("Review document scan");
            dialog.setHeaderText(null);
            dialog.getDialogPane().setContent(review);
            dialog.getDialogPane().setPrefWidth(700);
            dialog.getDialogPane().setStyle("-fx-background-color: white;");
            ButtonType create = new ButtonType("Create Chore", ButtonBar.ButtonData.OK_DONE);
            dialog.getDialogPane().getButtonTypes().addAll(create, ButtonType.CANCEL);
            Button createButton = (Button) dialog.getDialogPane().lookupButton(create);
            createButton.setStyle(PRIMARY_BTN);
            dialog.showAndWait().ifPresent(choice -> {
                if (choice == create && datePicker.getValue() != null && !choreTitle.getText().trim().isEmpty()) {
                    dao.addChore(new Chore(0, choreTitle.getText().trim(), datePicker.getValue(),
                            document.getDocumentType(), false, currentUser.getId(), "none"), document.getFilePath());
                    refreshChoreList();
                    Alert saved = new Alert(Alert.AlertType.INFORMATION, "Reminder created and linked to this document.", ButtonType.OK);
                    saved.setHeaderText("Added to your obligations");
                    saved.show();
                } else if (choice == create) {
                    Alert missing = new Alert(Alert.AlertType.WARNING, "Enter a chore title and confirm a date to create the chore.", ButtonType.OK);
                    missing.show();
                }
            });
        });
        scanTask.setOnFailed(event -> {
            scanButton.setDisable(false);
            scanButton.setText(idleLabel);
            Alert error = new Alert(Alert.AlertType.ERROR);
            error.setTitle("Document Scan Failed");
            error.setHeaderText("Could not scan " + document.getTitle());
            error.setContentText(scanTask.getException().getMessage());
            error.show();
        });
        Thread worker = new Thread(scanTask, "document-ocr");
        worker.setDaemon(true);
        worker.start();
    }

    private String defaultChoreTitle(String documentType, String documentTitle) {
        if ("Credit Card".equals(documentType)) return "Check credit card expiry: " + documentTitle;
        if ("Loan / EMI".equals(documentType)) return "Pay EMI: " + documentTitle;
        if ("Insurance".equals(documentType)) return "Renew insurance: " + documentTitle;
        if ("Passport".equals(documentType)) return "Renew passport: " + documentTitle;
        if ("College ID Card".equals(documentType)) return "Renew college ID: " + documentTitle;
        if ("National ID Card".equals(documentType)) return "Renew national ID: " + documentTitle;
        if ("Visa / Residence Permit".equals(documentType)) return "Renew visa or residence permit: " + documentTitle;
        if ("Vehicle Registration".equals(documentType)) return "Renew vehicle registration: " + documentTitle;
        if ("Driving Licence".equals(documentType)) return "Renew driving licence: " + documentTitle;
        return "Renew " + documentTitle;
    }

    public static void main(String[] args) {
        launch(args);
    }
}
