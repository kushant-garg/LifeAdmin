package com.lifeadmin.ui;

import com.lifeadmin.model.Chore;
import com.lifeadmin.model.ChoreStatus;
import com.lifeadmin.model.Recurrence;
import com.lifeadmin.service.ChoreService;
import javafx.event.ActionEvent;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

/**
 * Form for adding or editing a chore by hand. A document can optionally be
 * attached by dragging it in or browsing, but none is required.
 */
public class ChoreDialog extends Dialog<ChoreDialog.Result> {

    /** The edited chore plus an optional file to attach. */
    public record Result(Chore chore, Path attachment, ChoreStatus previousStatus) {
    }

    private final TextField title = new TextField();
    private final ComboBox<String> category = new ComboBox<>();
    private final TextArea description = new TextArea();
    private final DatePicker dueDate = new DatePicker();
    private final ComboBox<Recurrence> recurrence = new ComboBox<>();
    private final ComboBox<ChoreStatus> status = new ComboBox<>();
    private Path attachment;
    private DropZone attachZone;

    public ChoreDialog(Window owner, Chore existing, List<String> categories, LocalDate today) {
        initOwner(owner);
        Styles.apply(this);
        boolean editing = existing != null;
        setTitle(editing ? "Edit chore" : "New chore");
        setHeaderText(editing ? "Edit chore" : "New chore");

        category.setEditable(true);
        category.getItems().setAll(categories.isEmpty()
                ? List.of("General", "Bills", "Insurance", "Finance", "Identity", "Home", "Health")
                : categories);
        description.setPrefRowCount(3);
        description.setWrapText(true);
        description.setPromptText("Anything to remember, like an account number");
        recurrence.getItems().setAll(Recurrence.values());
        status.getItems().setAll(ChoreStatus.values());
        title.setPromptText("Pay electricity bill");

        Chore c = editing ? existing : new Chore("", today.plusDays(7));
        ChoreStatus previous = c.getStatus();
        title.setText(c.getTitle());
        category.setValue(c.getCategory());
        description.setText(c.getDescription());
        dueDate.setValue(c.getDueDate());
        recurrence.setValue(c.getRecurrence());
        status.setValue(c.getStatus());
        for (var control : List.of(category, dueDate, recurrence, status)) {
            control.setMaxWidth(Double.MAX_VALUE);
        }

        GridPane grid = new GridPane();
        grid.setHgap(14);
        grid.setVgap(4);
        ColumnConstraints half = new ColumnConstraints();
        half.setPercentWidth(50);
        half.setHgrow(Priority.ALWAYS);
        grid.getColumnConstraints().addAll(half, half);
        grid.add(field("Title", title), 0, 0, 2, 1);
        grid.add(field("Due date", dueDate), 0, 1);
        grid.add(field("Category", category), 1, 1);
        grid.add(field("Repeats", recurrence), 0, 2);
        grid.add(field("Status", status), 1, 2);
        grid.add(field("Notes", description), 0, 3, 2, 1);
        if (!editing) {
            attachZone = new DropZone(false, "Drop a file to attach", "", p -> true, "", file -> {
                attachment = file;
                attachZone.showChosen(file);
            });
            grid.add(field("Document (optional)", attachZone), 0, 4, 2, 1);
        }
        grid.setPrefWidth(460);
        getDialogPane().setContent(grid);

        ButtonType save = new ButtonType(editing ? "Save" : "Add chore", ButtonBar.ButtonData.OK_DONE);
        getDialogPane().getButtonTypes().addAll(save, ButtonType.CANCEL);

        // Keep the dialog open and explain, instead of closing on bad input.
        getDialogPane().lookupButton(save).addEventFilter(ActionEvent.ACTION, e -> {
            String problem = problem();
            if (problem != null) {
                e.consume();
                Alerts.warn(getDialogPane().getScene().getWindow(), "Check the form", problem);
            }
        });

        setResultConverter(button -> {
            if (button != save) {
                return null;
            }
            c.setTitle(title.getText().trim());
            c.setCategory(category.getEditor().getText());
            c.setDescription(description.getText());
            c.setDueDate(dueDate.getValue());
            c.setRecurrence(recurrence.getValue());
            c.setStatus(status.getValue());
            return new Result(c, attachment, previous);
        });
        setOnShown(e -> title.requestFocus());
    }

    private static VBox field(String label, javafx.scene.Node control) {
        Label l = new Label(label);
        l.getStyleClass().add("form-label");
        VBox box = new VBox(4, l, control);
        box.setPadding(new javafx.geometry.Insets(6, 0, 4, 0));
        return box;
    }

    private String problem() {
        if (title.getText() == null || title.getText().isBlank()) {
            return "Give the chore a title.";
        }
        if (title.getText().trim().length() > ChoreService.MAX_TITLE_LENGTH) {
            return "The title can be at most " + ChoreService.MAX_TITLE_LENGTH + " characters.";
        }
        if (dueDate.getValue() == null) {
            return "Choose a due date (type it as shown, or use the calendar button).";
        }
        return null;
    }
}
