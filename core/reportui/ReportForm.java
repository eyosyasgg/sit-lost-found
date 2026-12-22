package core.reportui;

import java.nio.file.Path;
import core.model.Item;
import core.model.User;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.List;
import java.util.function.BiConsumer;
import javafx.application.Platform;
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
 * The "report an item" screen. It lets the signed-in user choose between a Lost
 * and a Found report, shows the editor for that choice, and has a Cancel button.
 *
 * This class does no database work and no navigation. The App gives it two
 * callbacks (save and cancel) and tells it about progress with setBusy and
 * showMessage.
 */
public class ReportForm {

    static final String LOST_CHOICE = "I lost something";
    static final String FOUND_CHOICE = "I found something";

    /** Categories offered by both editors. */
    static final List<String> CATEGORIES = List.of(
            "Electronics", "Books & notes", "Clothing", "Keys",
            "ID & cards", "Bags", "Other");

    private static final String BAD_PHOTO_LINK =
            "The photo link must be a full web address starting with http:// or https://.";

    private User user;
    private BiConsumer<Item, Path> onSave;
    private Runnable onCancel;

    private ComboBox<String> typeBox;
    private VBox editorArea;
    private ScrollPane scroll;

    // Each editor is built once, so what the user typed is kept when they switch back and forth.
    private LostReportForm lostForm;
    private Node lostEditor;
    private FoundReportForm foundForm;
    private Node foundEditor;

    private boolean busy;

    /**
     * Builds the form.
     *
     * @param user     the signed-in user who is making the report
     * @param onSave   called with the new Item when a valid report is submitted
     * @param onCancel called when the user presses Cancel
     */
    public Parent create(User user, BiConsumer<Item, Path> onSave, Runnable onCancel) {
        if (user == null) {
            throw new IllegalArgumentException("A signed-in user is required to make a report.");
        }
        if (onSave == null) {
            throw new IllegalArgumentException("A save callback is required.");
        }
        this.user = user;
        this.onSave = onSave;
        this.onCancel = onCancel;
        this.lostForm = null;
        this.lostEditor = null;
        this.foundForm = null;
        this.foundEditor = null;
        this.busy = false;

        Label heading = new Label("Report an item");
        heading.setStyle("-fx-font-size: 20px; -fx-font-weight: bold;");

        Label typeLabel = new Label("This report is for:");
        typeBox = new ComboBox<>(FXCollections.observableArrayList(LOST_CHOICE, FOUND_CHOICE));
        typeBox.getSelectionModel().selectFirst();
        typeBox.setOnAction(e -> showEditor());

        HBox typeRow = new HBox(10, typeLabel, typeBox);
        typeRow.setAlignment(Pos.CENTER_LEFT);

        Label legend = new Label("Fields marked * are required.");
        legend.setStyle("-fx-text-fill: #555555;");

        VBox top = new VBox(10, heading, typeRow, legend);
        top.setPadding(new Insets(16, 16, 8, 16));

        // Only this area changes when the user switches between Lost and Found.
        editorArea = new VBox();
        editorArea.setPadding(new Insets(8, 16, 8, 16));
        scroll = new ScrollPane(editorArea);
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
        root.setPrefWidth(560);
        root.setPrefHeight(640);

        showEditor();
        return root;
    }

    /**
     * Tells the form that the App is saving (true) or has finished (false).
     * While busy the editors cannot be submitted again and the type cannot be
     * changed. Everything the user typed stays in place.
     */
    public void setBusy(boolean busy) {
        this.busy = busy;
        if (typeBox != null) {
            typeBox.setDisable(busy);
        }
        if (lostForm != null) {
            lostForm.setBusy(busy);
        }
        if (foundForm != null) {
            foundForm.setBusy(busy);
        }
    }

    /** Shows a message (for example a failed save) on the editor the user is looking at. */
    public void showMessage(String message) {
        if (typeBox == null) {
            return; // create() has not been called yet
        }
        showEditor();
        if (isLostSelected()) {
            lostForm.showMessage(message);
        } else {
            foundForm.showMessage(message);
        }
        // The message sits near the Submit button; scroll down so it cannot be missed.
        Platform.runLater(() -> scroll.setVvalue(1.0));
    }

    /**
     * Checks an optional photo link.
     *
     * @return null when the link is empty or a proper http/https address with a host,
     *         otherwise a short message that explains the problem
     */
    static String photoLinkProblem(String link) {
        if (link == null || link.isBlank()) {
            return null; // the photo is optional
        }
        String text = link.trim();
        if (text.chars().anyMatch(Character::isWhitespace)) {
            return BAD_PHOTO_LINK;
        }
        try {
            URI uri = new URI(text);
            String scheme = uri.getScheme();
            boolean web = "http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme);
            String host = uri.getHost();
            if (!uri.isAbsolute() || !web || host == null || host.isBlank()) {
                return BAD_PHOTO_LINK;
            }
        } catch (URISyntaxException e) {
            return BAD_PHOTO_LINK;
        }
        return null;
    }

    private void cancel() {
        if (onCancel != null) {
            onCancel.run();
        }
    }

    private boolean isLostSelected() {
        return LOST_CHOICE.equals(typeBox.getValue());
    }

    /** Replaces the editor area with the editor for the chosen type. */
    private void showEditor() {
        if (isLostSelected()) {
            if (lostForm == null) {
                lostForm = new LostReportForm();
                lostEditor = lostForm.build(user, onSave);
                lostForm.setBusy(busy);
            }
            editorArea.getChildren().setAll(lostEditor);
        } else {
            if (foundForm == null) {
                foundForm = new FoundReportForm();
                foundEditor = foundForm.build(user, onSave);
                foundForm.setBusy(busy);
            }
            editorArea.getChildren().setAll(foundEditor);
        }
    }
}
