package core.reportui;

import core.model.Item;
import core.model.User;
import java.util.List;
import java.util.function.Consumer;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/**
 * The shell of the "report an item" screen. It lets the signed-in user choose
 * between a Lost and a Found report, shows the editor for that choice, and has
 * a Cancel button.
 *
 * This class does no database work and no navigation. The App gives it two
 * callbacks: one for a finished report and one for cancel.
 */
public class ReportForm {

    static final String LOST_CHOICE = "I lost something";
    static final String FOUND_CHOICE = "I found something";

    /** Categories offered by both editors. */
    static final List<String> CATEGORIES = List.of(
            "Electronics", "Books & notes", "Clothing", "Keys",
            "ID & cards", "Bags", "Other");

    private User user;
    private Consumer<Item> onSave;
    private Runnable onCancel;

    private ComboBox<String> typeBox;
    private VBox editorArea;

    // Each editor is built once, so what the user typed is kept when they switch back and forth.
    private Node lostEditor;

    /**
     * Builds the form.
     *
     * @param user     the signed-in user who is making the report
     * @param onSave   called with the new Item when a valid report is submitted
     * @param onCancel called when the user presses Cancel
     */
    public Parent create(User user, Consumer<Item> onSave, Runnable onCancel) {
        if (user == null) {
            throw new IllegalArgumentException("A signed-in user is required to make a report.");
        }
        if (onSave == null) {
            throw new IllegalArgumentException("A save callback is required.");
        }
        this.user = user;
        this.onSave = onSave;
        this.onCancel = onCancel;
        this.lostEditor = null;

        Label heading = new Label("Report an item");
        heading.setStyle("-fx-font-size: 20px; -fx-font-weight: bold;");

        Label typeLabel = new Label("This report is for:");
        typeBox = new ComboBox<>(FXCollections.observableArrayList(LOST_CHOICE, FOUND_CHOICE));
        typeBox.getSelectionModel().selectFirst();
        typeBox.setOnAction(e -> showEditor());

        HBox typeRow = new HBox(10, typeLabel, typeBox);
        typeRow.setAlignment(Pos.CENTER_LEFT);

        VBox top = new VBox(10, heading, typeRow);
        top.setPadding(new Insets(16, 16, 8, 16));

        // Only this area changes when the user switches between Lost and Found.
        editorArea = new VBox();
        editorArea.setPadding(new Insets(8, 16, 8, 16));
        ScrollPane scroll = new ScrollPane(editorArea);
        scroll.setFitToWidth(true);

        Button cancelButton = new Button("Cancel");
        cancelButton.setOnAction(e -> cancel());
        HBox bottom = new HBox(cancelButton);
        bottom.setAlignment(Pos.CENTER_RIGHT);
        bottom.setPadding(new Insets(8, 16, 16, 16));

        BorderPane root = new BorderPane();
        root.setTop(top);
        root.setCenter(scroll);
        root.setBottom(bottom);

        showEditor();
        return root;
    }

    private void cancel() {
        if (onCancel != null) {
            onCancel.run();
        }
    }

    /** Replaces the editor area with the editor for the chosen type. */
    private void showEditor() {
        if (LOST_CHOICE.equals(typeBox.getValue())) {
            if (lostEditor == null) {
                lostEditor = new LostReportForm().build(user, onSave);
            }
            editorArea.getChildren().setAll(lostEditor);
        } else {
            editorArea.getChildren().setAll(placeholder("The Found report editor is not ready yet."));
        }
    }

    private static Label placeholder(String message) {
        Label label = new Label(message);
        label.setWrapText(true);
        return label;
    }
}
