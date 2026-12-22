package core.reportui;

import java.nio.file.Path;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.stage.FileChooser;

/** Only the native picker can set a local path. Typed text is always a web link. */
final class PhotoField extends HBox {
    private final TextField link = new TextField();
    private final Label filename = new Label();
    private final Button choose = new Button("Choose photo");
    private Path file;

    PhotoField() {
        super(8);
        setAlignment(Pos.CENTER_LEFT);
        link.setPromptText("Paste a link or choose JPG / PNG up to 5 MB");
        HBox.setHgrow(link, Priority.ALWAYS);
        HBox.setHgrow(filename, Priority.ALWAYS);
        filename.setMaxWidth(Double.MAX_VALUE);
        choose.setOnAction(event -> {
            if (file != null) {
                select(null);
                return;
            }
            FileChooser picker = new FileChooser();
            picker.setTitle("Choose a report photo (up to 5 MB)");
            picker.getExtensionFilters().add(new FileChooser.ExtensionFilter(
                    "JPEG or PNG", "*.jpg", "*.jpeg", "*.png", "*.JPG", "*.JPEG", "*.PNG"));
            var selected = picker.showOpenDialog(getScene().getWindow());
            if (selected != null) select(selected.toPath());
        });
        select(null);
    }

    void select(Path selected) {
        file = selected;
        filename.setText(file == null ? "" : file.getFileName().toString());
        choose.setText(file == null ? "Choose photo" : "Remove photo");
        getChildren().setAll(file == null ? link : filename, choose);
    }

    String link() { return file == null ? link.getText().trim() : ""; }
    Path file() { return file; }
}
