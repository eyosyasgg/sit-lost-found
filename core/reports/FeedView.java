package core.reports;

import core.model.Item;
import core.reportui.ReportPhotos;
import core.model.LostItem;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.TreeMap;
import java.util.function.Consumer;

/**
 * The report feed: a filterable list of lost and found reports.
 * It only shows the items it is given. Loading and saving happen elsewhere.
 * Call every method on the JavaFX application thread.
 */
public class FeedView {

    static final String ALL = "All";
    static final String OPEN = "Open";
    static final String RESOLVED = "Resolved";

    private final Consumer<Item> onOpen;
    private final BorderPane root = new BorderPane();
    private final TextField keywordField = new TextField();
    private final ComboBox<String> categoryBox = new ComboBox<>();
    private final ComboBox<String> statusBox = new ComboBox<>();
    private final ObservableList<Item> shown = FXCollections.observableArrayList();
    private final ListView<Item> list = new ListView<>(shown);
    private final Button openButton = new Button("Open");
    private final Label countLabel = new Label();
    private List<Item> allItems = List.of();

    public FeedView(Consumer<Item> onOpen) {
        this.onOpen = Objects.requireNonNull(onOpen, "onOpen callback is required.");

        keywordField.setPromptText("Search title, description or location");
        HBox.setHgrow(keywordField, Priority.ALWAYS);

        categoryBox.getItems().setAll(ALL);
        categoryBox.setValue(ALL);
        categoryBox.setAccessibleText("Category filter");

        statusBox.getItems().setAll(OPEN, RESOLVED, ALL);
        statusBox.setValue(OPEN);
        statusBox.setAccessibleText("Status filter");

        keywordField.textProperty().addListener((obs, old, now) -> applyFilters());
        categoryBox.valueProperty().addListener((obs, old, now) -> applyFilters());
        statusBox.valueProperty().addListener((obs, old, now) -> applyFilters());

        list.setAccessibleText("Reports");
        list.setCellFactory(view -> new ReportCell());
        list.setPlaceholder(new Label("No reports match these filters."));
        list.setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.ENTER) {
                openSelected();
                event.consume();
            }
        });
        list.setOnMouseClicked(event -> {
            if (event.getButton() == MouseButton.PRIMARY && event.getClickCount() == 2) {
                openSelected();
            }
        });

        openButton.setDisable(true);
        openButton.setOnAction(event -> openSelected());
        list.getSelectionModel().selectedItemProperty()
                .addListener((obs, old, now) -> openButton.setDisable(now == null));

        HBox filters = new HBox(8,
                keywordField,
                new Label("Category"), categoryBox,
                new Label("Status"), statusBox);
        filters.setAlignment(Pos.CENTER_LEFT);
        filters.setPadding(new Insets(0, 0, 8, 0));

        HBox footer = new HBox(8, countLabel, spacer(), openButton);
        footer.setAlignment(Pos.CENTER_LEFT);
        footer.setPadding(new Insets(8, 0, 0, 0));

        root.setTop(filters);
        root.setCenter(list);
        root.setBottom(footer);
        root.setPadding(new Insets(12));

        applyFilters();
    }

    public Parent node() {
        return root;
    }

    /**
     * Replaces the reports shown. Filters stay as they are, and the selected
     * report stays selected if a report with the same id is still shown.
     */
    public void setItems(List<Item> items) {
        List<Item> copy = new ArrayList<>();
        if (items != null) {
            for (Item item : items) {
                if (item != null) {
                    copy.add(item);
                }
            }
        }
        allItems = List.copyOf(copy);
        refreshCategories();
        applyFilters();
    }

    private void refreshCategories() {
        String selected = categoryBox.getValue();
        TreeMap<String, String> categories = new TreeMap<>();
        for (Item item : allItems) {
            String tag = item.getCategoryTag();
            categories.putIfAbsent(tag.toLowerCase(Locale.ROOT), tag);
        }
        // Keep the chosen category available so a refresh does not reset the filter.
        if (selected != null && !selected.equals(ALL)) {
            categories.putIfAbsent(selected.toLowerCase(Locale.ROOT), selected);
        }

        List<String> options = new ArrayList<>();
        options.add(ALL);
        options.addAll(categories.values());
        if (!categoryBox.getItems().equals(options)) {
            categoryBox.getItems().setAll(options);
            categoryBox.setValue(selected == null ? ALL : selected);
        }
    }

    private void applyFilters() {
        Item selected = list.getSelectionModel().getSelectedItem();
        String selectedId = selected == null ? null : selected.getId();

        String keyword = keywordField.getText();
        String category = categoryBox.getValue();
        String status = statusBox.getValue();

        List<Item> matches = new ArrayList<>();
        for (Item item : allItems) {
            if (matchesStatus(item, status) && item.matchesQuery(keyword, category)) {
                matches.add(item);
            }
        }
        shown.setAll(matches);

        list.getSelectionModel().clearSelection();
        if (selectedId != null) {
            for (int i = 0; i < shown.size(); i++) {
                if (selectedId.equals(shown.get(i).getId())) {
                    list.getSelectionModel().select(i);
                    list.getFocusModel().focus(i);
                    break;
                }
            }
        }

        countLabel.setText(shown.size() + (shown.size() == 1 ? " report" : " reports"));
    }

    private static boolean matchesStatus(Item item, String status) {
        if (RESOLVED.equals(status)) {
            return item.isResolved();
        }
        if (ALL.equals(status)) {
            return true;
        }
        return !item.isResolved();
    }

    private void openSelected() {
        Item selected = list.getSelectionModel().getSelectedItem();
        if (selected != null) {
            onOpen.accept(selected);
        }
    }

    private static HBox spacer() {
        HBox spacer = new HBox();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        return spacer;
    }

    /** One row: type, urgency, title, then location and status. */
    private static final class ReportCell extends ListCell<Item> {
        private final Label type = new Label();
        private final Label urgent = new Label("URGENT");
        private final Label title = new Label();
        private final Label details = new Label();
        private final VBox content;
        private final HBox row = new HBox(14);

        ReportCell() {
            type.setStyle("-fx-font-weight: bold;");
            urgent.setStyle("-fx-font-weight: bold; -fx-text-fill: #b00020;");
            title.setStyle("-fx-font-weight: bold;");
            details.setStyle("-fx-opacity: 0.75;");
            HBox heading = new HBox(8, type, urgent, title);
            heading.setAlignment(Pos.CENTER_LEFT);
            content = new VBox(5, heading, details);
            row.setAlignment(Pos.CENTER_LEFT);
        }

        @Override
        protected void updateItem(Item item, boolean empty) {
            super.updateItem(item, empty);
            setText(null);
            if (empty || item == null) {
                setGraphic(null);
                setAccessibleText(null);
                return;
            }
            boolean isUrgent = item instanceof LostItem lost && lost.isUrgent();
            String status = item.isResolved() ? RESOLVED : OPEN;

            type.setText(item.getReportType());
            urgent.setVisible(isUrgent);
            urgent.setManaged(isUrgent);
            title.setText(item.getTitle());
            details.setText(item.getLocation() + "  ·  " + status);
            var picture = ReportPhotos.picture(item, 68);
            row.getChildren().clear();
            if (picture != null) row.getChildren().add(picture);
            row.getChildren().add(content);
            setGraphic(row);
            setAccessibleText(item.getReportType() + (isUrgent ? ", urgent" : "") + ", "
                    + item.getTitle() + ", " + item.getLocation() + ", " + status);
        }
    }
}
