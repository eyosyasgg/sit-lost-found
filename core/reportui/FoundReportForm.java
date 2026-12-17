package core.reportui;

import core.model.FoundItem;
import core.model.Item;
import core.model.User;
import java.util.function.Consumer;
import javafx.collections.FXCollections;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;

/**
 * The editor for a Found report. It collects the shared report fields, an optional
 * photo link, an optional drop-off location and an optional ownership question,
 * then creates a FoundItem for the signed-in user and hands it to the save callback.
 *
 * A blank drop-off means the finder still has the item ("With finder"); FoundItem
 * applies that default. The app never collects or stores an answer to the question.
 */
final class FoundReportForm {

    private final TextField titleField = new TextField();
    private final TextArea descriptionArea = new TextArea();
    private final ComboBox<String> categoryBox = new ComboBox<>();
    private final TextField locationField = new TextField();
    private final TextField photoField = new TextField();
    private final TextField dropoffField = new TextField();
    private final TextField questionField = new TextField();
    private final Label questionNote = new Label(
            "Do not type the answer. If someone claims the item, you ask them this "
            + "question when they contact you.");
    private final Label statusLabel = new Label();
    private boolean busy;
    private boolean submitted;
    private final Button submitButton = new Button("Submit found report");

    Node build(User user, Consumer<Item> onSave) {
        titleField.setPromptText("For example: Blue water bottle");
        descriptionArea.setPromptText("Describe it, but leave out one detail only the owner would know");
        descriptionArea.setPrefRowCount(4);
        descriptionArea.setWrapText(true);
        categoryBox.setItems(FXCollections.observableArrayList(ReportForm.CATEGORIES));
        categoryBox.setPromptText("Choose a category");
        categoryBox.setMaxWidth(Double.MAX_VALUE);
        locationField.setPromptText("Where did you find it?");
        photoField.setPromptText("https://... (optional)");
        dropoffField.setPromptText("Leave empty if you still have it (With finder)");
        questionField.setPromptText("Something only the owner would know (optional)");
        questionNote.setWrapText(true);

        statusLabel.setStyle("-fx-text-fill: #b00020;");
        statusLabel.setWrapText(true);

        submitButton.setOnAction(e -> submit(user, onSave));

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        ColumnConstraints labelColumn = new ColumnConstraints();
        labelColumn.setMinWidth(150);
        ColumnConstraints fieldColumn = new ColumnConstraints();
        fieldColumn.setHgrow(Priority.ALWAYS);
        grid.getColumnConstraints().addAll(labelColumn, fieldColumn);

        int row = 0;
        grid.add(new Label("Title *"), 0, row);
        grid.add(titleField, 1, row++);
        grid.add(new Label("Description *"), 0, row);
        grid.add(descriptionArea, 1, row++);
        grid.add(new Label("Category *"), 0, row);
        grid.add(categoryBox, 1, row++);
        grid.add(new Label("Found at *"), 0, row);
        grid.add(locationField, 1, row++);
        grid.add(new Label("Photo link"), 0, row);
        grid.add(photoField, 1, row++);
        grid.add(new Label("Drop-off location"), 0, row);
        grid.add(dropoffField, 1, row++);
        grid.add(new Label("Ownership question"), 0, row);
        grid.add(questionField, 1, row++);
        grid.add(questionNote, 1, row++);
        grid.add(statusLabel, 1, row++);
        grid.add(submitButton, 1, row);
        return grid;
    }

    private void submit(User user, Consumer<Item> onSave) {
        // One submit at a time: ignore clicks while busy or while the App is still answering.
        if (busy || submitted) {
            return;
        }
        String title = clean(titleField.getText());
        String description = clean(descriptionArea.getText());
        String category = categoryBox.getValue();
        String location = clean(locationField.getText());
        String photo = clean(photoField.getText());

        if (title.isEmpty()) {
            complain("Please enter a title.", titleField);
            return;
        }
        if (description.isEmpty()) {
            complain("Please describe the item.", descriptionArea);
            return;
        }
        if (category == null) {
            complain("Please choose a category.", categoryBox);
            return;
        }
        if (location.isEmpty()) {
            complain("Please say where you found it.", locationField);
            return;
        }

        String photoProblem = ReportForm.photoLinkProblem(photo);
        if (photoProblem != null) {
            complain(photoProblem, photoField);
            return;
        }

        FoundItem item;
        try {
            // FoundItem turns a blank drop-off into "With finder" and a blank question into "no question".
            item = new FoundItem(user, title, description, category, location,
                    photo.isEmpty() ? null : photo,
                    clean(dropoffField.getText()), clean(questionField.getText()));
        } catch (IllegalArgumentException ex) {
            complain(ex.getMessage(), null);
            return;
        }
        statusLabel.setText("");
        submitted = true;
        onSave.accept(item);
    }

    /**
     * Called by the App: true while it is saving, false when it has finished.
     * Nothing the user typed is cleared.
     */
    void setBusy(boolean busy) {
        this.busy = busy;
        if (!busy) {
            submitted = false;
        }
        titleField.setDisable(busy);
        descriptionArea.setDisable(busy);
        categoryBox.setDisable(busy);
        locationField.setDisable(busy);
        photoField.setDisable(busy);
        dropoffField.setDisable(busy);
        questionField.setDisable(busy);
        submitButton.setDisable(busy);
        submitButton.setText(busy ? "Saving..." : "Submit found report");
    }

    /** Shows a message (for example a failed save) and lets the user try again. */
    void showMessage(String message) {
        submitted = false;
        statusLabel.setText(message == null ? "" : message);
    }

    private void complain(String message, Node fieldToFocus) {
        statusLabel.setText(message);
        if (fieldToFocus != null) {
            fieldToFocus.requestFocus();
        }
    }

    private static String clean(String value) {
        return value == null ? "" : value.trim();
    }
}
