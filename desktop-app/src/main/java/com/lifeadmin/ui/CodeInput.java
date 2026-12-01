package com.lifeadmin.ui;

import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;

/**
 * Six one-digit boxes for an email code. Typing moves to the next box,
 * Backspace on an empty box goes back, and pasting "482913" fills them all.
 */
public class CodeInput extends HBox {

    private static final int LENGTH = 6;
    private final TextField[] boxes = new TextField[LENGTH];
    private Runnable onComplete = () -> { };

    public CodeInput() {
        super(8);
        for (int i = 0; i < LENGTH; i++) {
            TextField box = new TextField();
            box.setId("code-" + i);
            box.getStyleClass().add("code-box");
            final int index = i;
            box.setTextFormatter(new TextFormatter<String>(change -> {
                String added = change.getControlNewText();
                if (added.length() > 1 && added.replaceAll("\\D", "").length() > 1) {
                    fill(index, added.replaceAll("\\D", "")); // pasted several digits
                    return null;
                }
                return added.matches("\\d?") ? change : null;
            }));
            box.textProperty().addListener((o, old, now) -> {
                if (now.length() == 1) {
                    if (index < LENGTH - 1) {
                        boxes[index + 1].requestFocus();
                    }
                    if (isComplete()) {
                        onComplete.run();
                    }
                }
            });
            box.setOnKeyPressed(e -> {
                if (e.getCode() == KeyCode.BACK_SPACE && box.getText().isEmpty() && index > 0) {
                    boxes[index - 1].clear();
                    boxes[index - 1].requestFocus();
                } else if (e.getCode() == KeyCode.LEFT && index > 0) {
                    boxes[index - 1].requestFocus();
                } else if (e.getCode() == KeyCode.RIGHT && index < LENGTH - 1) {
                    boxes[index + 1].requestFocus();
                }
            });
            boxes[i] = box;
            getChildren().add(box);
        }
    }

    private void fill(int from, String digits) {
        for (int i = 0; i < digits.length() && from + i < LENGTH; i++) {
            boxes[from + i].setText(String.valueOf(digits.charAt(i)));
        }
    }

    /** Puts a whole code in (used by paste and by tests). */
    public void setCode(String code) {
        clear();
        fill(0, code.replaceAll("\\D", ""));
    }

    public String getCode() {
        StringBuilder sb = new StringBuilder();
        for (TextField b : boxes) {
            sb.append(b.getText());
        }
        return sb.toString();
    }

    public boolean isComplete() {
        return getCode().length() == LENGTH;
    }

    public void clear() {
        for (TextField b : boxes) {
            b.clear();
        }
    }

    public void focusFirst() {
        boxes[0].requestFocus();
    }

    /** Called when all six digits are filled in. */
    public void setOnComplete(Runnable onComplete) {
        this.onComplete = onComplete;
    }
}
