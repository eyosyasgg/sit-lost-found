package core.reportui;

import core.model.Item;
import core.model.LostItem;
import core.model.User;
import java.util.function.Consumer;
import javafx.collections.FXCollections;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;

/**
 * The editor for a Lost report. It collects the shared report fields, an optional
 * photo link, an optional last-seen time and an urgency flag, then creates a
 * LostItem for the signed-in user and hands it to the save callback.
 *
 * Required fields are checked here first, so a blank field keeps the user on the
 * form with a clear message and nothing is sent.
 */
final class LostReportForm {

    private final TextField titleField = new TextField();
    private final TextArea descriptionArea = new TextArea();
    private final ComboBox<String> categoryBox = new ComboBox<>();
    private final TextField locationField = new TextField();
    private final TextField lastSeenField = new TextField();
    private final TextField photoField = new TextField();
    private final CheckBox urgentBox = new CheckBox("This is urgent (for example an ID, keys or a medical item)");
    private final Label statusLabel = new Label();
    private boolean busy;
    private boolean submitted;
    private final Button submitButton = new Button("Submit lost report");

    Node build(User user, Consumer<Item> onSave) {
        titleField.setPromptText("For example: Black backpack");
        descriptionArea.setPromptText("Colour, brand, anything that makes it easy to recognise");
        descriptionArea.setPrefRowCount(4);
        descriptionArea.setWrapText(true);
        categoryBox.setItems(FXCollections.observableArrayList(ReportForm.CATEGORIES));
        categoryBox.setPromptText("Choose a category");
        categoryBox.setMaxWidth(Double.MAX_VALUE);
        locationField.setPromptText("Where do you think you lost it?");
        lastSeenField.setPromptText("For example: Tuesday around 3 PM (optional)");
        photoField.setPromptText("https://... (optional)");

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
        grid.add(new Label("Location *"), 0, row);
        grid.add(locationField, 1, row++);
        grid.add(new Label("Last seen time"), 0, row);
        grid.add(lastSeenField, 1, row++);
        grid.add(new Label("Photo link"), 0, row);
        grid.add(photoField, 1, row++);
        grid.add(urgentBox, 1, row++);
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
            complain("Please say where you lost it.", locationField);
            return;
        }

        String photoProblem = ReportForm.photoLinkProblem(photo);
        if (photoProblem != null) {
            complain(photoProblem, photoField);
            return;
        }

        LostItem item;
        try {
            // A blank last-seen time becomes "Not specified" inside LostItem.
            item = new LostItem(user, title, description, category, location,
                    photo.isEmpty() ? null : photo,
                    clean(lastSeenField.getText()), urgentBox.isSelected());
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
        lastSeenField.setDisable(busy);
        urgentBox.setDisable(busy);
        submitButton.setDisable(busy);
        submitButton.setText(busy ? "Saving..." : "Submit lost report");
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
