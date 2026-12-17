package core.reportui;

import core.model.FoundItem;
import core.model.Item;
import core.model.LostItem;
import core.model.User;
import java.time.format.DateTimeFormatter;
import java.util.function.Consumer;
import javafx.geometry.Insets;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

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
                ? "-fx-font-weight: bold; -fx-text-fill: #555555;"
                : "-fx-font-weight: bold; -fx-text-fill: #1b7f3b;");

        VBox header = new VBox(6, title, type, status);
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
            row = addRow(grid, row, "Drop-off", foundItem.getDropoffLocation());
            if (foundItem.requiresVerification()) {
                row = addRow(grid, row, "Ownership question", foundItem.getVerificationQuestion());
            }
        }

        row = addRow(grid, row, "Reported by", item.getReporterName());
        row = addRow(grid, row, "Contact", item.getReporterContactInfo());
        row = addRow(grid, row, "Reported on",
                item.getCreatedAt() == null ? null : WHEN.format(item.getCreatedAt()));

        VBox content = new VBox(16, header, grid);
        content.setPadding(new Insets(16));

        // ----- optional photo -----
        String photo = item.getImageUrl();
        if (photo != null && !photo.isBlank()) {
            Button photoButton = new Button("View photo");
            photoButton.setOnAction(e -> {
                if (openPhoto != null) {
                    openPhoto.accept(photo.trim());
                }
            });
            content.getChildren().add(photoButton);
        }

        // ----- Resolve: only for an open report and an allowed user -----
        boolean canResolve = !item.isResolved() && user != null && item.canResolve(user);
        if (canResolve) {
            Button resolveButton = new Button("Mark as resolved");
            resolveButton.setOnAction(e -> {
                // Disabled right away so one click can only ask for one resolve.
                resolveButton.setDisable(true);
                if (onResolve != null) {
                    onResolve.run();
                }
            });
            content.getChildren().add(resolveButton);
        }

        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        return scroll;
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
