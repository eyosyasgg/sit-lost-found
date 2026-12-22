package core.reportui;

import core.model.FoundItem;
import core.model.Item;
import core.model.LostItem;
import core.model.User;
import java.time.format.DateTimeFormatter;
import java.util.function.Consumer;
import javafx.animation.PauseTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.layout.HBox;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

/**
 * The details screen for one report. It shows the shared fields, the reporter's
 * contact, the details that belong to the Lost or Found type, and the optional
 * ownership question.
 *
 * The screen only displays data. Resolving and opening a photo are handed back to
 * the App through callbacks, and the App does the database work.
 */
public class ReportDetails {

    private static final String NOT_SPECIFIED = "Not specified";

    // The value FoundItem uses when the finder did not give a drop-off place.
    private static final String WITH_FINDER = "With finder";
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm");

    /**
     * Builds the details view.
     *
     * @param item      the report to show
     * @param user      the signed-in user (decides whether Resolve is offered)
     * @param onResolve called once each time the user presses Resolve
     * @param openPhoto called with the photo link when the user asks to see the photo
     */
    public Parent show(Item item, User user, Runnable onResolve, Consumer<String> openPhoto) {
        if (item == null) {
            throw new IllegalArgumentException("A report is required to show its details.");
        }

        // ----- header: title, type and status -----
        Label title = new Label(item.getTitle());
        title.setWrapText(true);
        title.setStyle("-fx-font-size: 20px; -fx-font-weight: bold;");

        boolean lost = item instanceof LostItem;
        Label type = new Label(lost ? "Lost report" : "Found report");

        Label status = new Label(item.isResolved() ? "Resolved" : "Open");
        status.setStyle(item.isResolved()
                ? "-fx-font-weight: bold; -fx-font-size: 14px; -fx-text-fill: #444444;"
                    + " -fx-background-color: #e4e4e4; -fx-background-radius: 10; -fx-padding: 2 10 2 10;"
                : "-fx-font-weight: bold; -fx-font-size: 14px; -fx-text-fill: #1b7f3b;"
                    + " -fx-background-color: #e3f3e8; -fx-background-radius: 10; -fx-padding: 2 10 2 10;");

        VBox header = new VBox(6, title, type, status);
        if (item.isResolved()) {
            Label resolvedNote = new Label("This report has been resolved. No further action is needed.");
            resolvedNote.setWrapText(true);
            header.getChildren().add(resolvedNote);
        }
        if (item instanceof LostItem lostItem && lostItem.isUrgent()) {
            Label urgent = new Label("URGENT");
            urgent.setStyle("-fx-font-weight: bold; -fx-text-fill: #b00020;");
            header.getChildren().add(urgent);
        }

        // ----- details table -----
        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(8);
        ColumnConstraints labelColumn = new ColumnConstraints();
        labelColumn.setMinWidth(130);
        ColumnConstraints valueColumn = new ColumnConstraints();
        valueColumn.setHgrow(Priority.ALWAYS);
        grid.getColumnConstraints().addAll(labelColumn, valueColumn);

        int row = 0;
        row = addRow(grid, row, "Category", item.getCategoryTag());
        row = addRow(grid, row, "Description", item.getDescription());
        row = addRow(grid, row, lost ? "Location" : "Found at", item.getLocation());

        if (item instanceof LostItem lostItem) {
            row = addRow(grid, row, "Last seen", lostItem.getLastSeenTime());
        } else if (item instanceof FoundItem foundItem) {
            row = addRow(grid, row, "Custody", describeCustody(foundItem.getDropoffLocation()));
            if (foundItem.requiresVerification()) {
                row = addRow(grid, row, "Ownership question", foundItem.getVerificationQuestion());
                row = addNote(grid, row,
                        "The finder may ask you this question to check that the item is yours "
                        + "when you contact them. Nothing you do on this screen saves an answer, "
                        + "claims the item or marks it resolved.");
            }
        }

        row = addRow(grid, row, "Reported by", item.getReporterName());
        row = addRow(grid, row, "Contact", item.getReporterContactInfo());
        row = addRow(grid, row, "Reported on",
                item.getCreatedAt() == null ? null : WHEN.format(item.getCreatedAt()));

        var picture = ReportPhotos.picture(item, 208);
        VBox content = new VBox(16);
        if (picture == null) {
            content.getChildren().add(header);
        } else {
            HBox summary = new HBox(20, picture, header);
            summary.setAlignment(Pos.CENTER_LEFT);
            content.getChildren().add(summary);
        }
        content.getChildren().add(grid);
        content.setPadding(new Insets(16));

        // ----- optional photo: a button only for a valid http/https link -----
        String photo = item.getImageUrl();
        if (picture == null && photo != null && !photo.isBlank()) {
            String link = photo.trim();
            if (ReportForm.photoLinkProblem(link) != null) {
                content.getChildren().add(new Label("Photo link: this is not a valid web address, so it cannot be opened."));
            } else if (openPhoto != null) {
                Button photoButton = new Button("Open photo link");
                photoButton.setOnAction(e -> openPhoto.accept(link));
                content.getChildren().add(photoButton);
            } else {
                content.getChildren().add(new Label("Photo link: " + link));
            }
        }

        // ----- Resolve: only for an open report and an allowed user -----
        boolean canResolve = !item.isResolved() && user != null && item.canResolve(user);
        if (canResolve) {
            Button resolveButton = new Button("Mark as resolved");
            resolveButton.setOnAction(e -> {
                // Locked for a few seconds so one click asks for one resolve. If the App
                // reports a failure it keeps this screen, so the button comes back for a retry.
                resolveButton.setDisable(true);
                resolveButton.setText("Resolving...");
                PauseTransition unlock = new PauseTransition(Duration.seconds(3));
                unlock.setOnFinished(done -> {
                    resolveButton.setText("Mark as resolved");
                    resolveButton.setDisable(false);
                });
                unlock.play();
                if (onResolve != null) {
                    onResolve.run();
                }
            });
            content.getChildren().add(resolveButton);
        }

        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.setPrefWidth(560);
        return scroll;
    }

    /** Says in plain words where the found item is. */
    private static String describeCustody(String dropoff) {
        if (dropoff == null || dropoff.isBlank() || WITH_FINDER.equalsIgnoreCase(dropoff.trim())) {
            return "With the finder. Contact the finder to arrange collection.";
        }
        return "Dropped off at " + dropoff.trim() + ".";
    }

    /** Adds a small explanation line under the label and value columns. */
    private static int addNote(GridPane grid, int row, String text) {
        Label note = new Label(text);
        note.setWrapText(true);
        note.setStyle("-fx-text-fill: #555555;");
        grid.add(note, 1, row);
        return row + 1;
    }

    /** Adds one "label: value" row. A missing value is shown as "Not specified", never as null. */
    private static int addRow(GridPane grid, int row, String label, String value) {
        Label name = new Label(label);
        name.setStyle("-fx-font-weight: bold;");
        Label text = new Label(value == null || value.isBlank() ? NOT_SPECIFIED : value.trim());
        text.setWrapText(true);
        grid.add(name, 0, row);
        grid.add(text, 1, row);
        return row + 1;
    }
}
