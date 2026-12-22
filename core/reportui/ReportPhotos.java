package core.reportui;

import core.model.Item;
import core.reports.PhotoStorage;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;

/** Load only our bucket automatically. External links still require an explicit click. */
public final class ReportPhotos {
    private static final java.util.concurrent.ExecutorService WORKERS = Executors.newFixedThreadPool(3, task -> {
        Thread worker = new Thread(task, "report-photo");
        worker.setDaemon(true);
        return worker;
    });
    // Accessed on the JavaFX thread. Share in-flight fetches between recycled cells and details.
    private static final LinkedHashMap<String, CompletableFuture<Image>> CACHE = new LinkedHashMap<>();

    private static final java.util.Map<Item, Image> LOCAL =
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    public static void attachLocal(Item item, java.nio.file.Path file) throws IOException {
        byte[] data = core.reports.PhotoFile.preview(file);
        LOCAL.put(item, new Image(new ByteArrayInputStream(data), 640, 640, true, true));
    }

    private ReportPhotos() {}

    private static volatile boolean configuredStorage;

    public static void useConfiguredStorage(boolean enabled) {
        configuredStorage = enabled;
    }

    public static Node picture(Item item, int size) {
        Image local = LOCAL.get(item);
        if (local != null) {
            ImageView view = new ImageView(local);
            view.setFitWidth(size);
            view.setFitHeight(size);
            view.setPreserveRatio(true);
            return view;
        }
        String ref = item.getImageUrl();
        if (!PhotoStorage.isPhoto(ref)) return DemoPhotos.picture(item, size);

        var panel = new StackPane(new Label("…"));
        panel.setPrefSize(size, size);
        panel.setMinSize(size, size);
        panel.setMaxSize(size, size);
        var future = CACHE.computeIfAbsent(ref, key ->
                CompletableFuture.supplyAsync(() -> load(key), WORKERS));
        if (CACHE.size() > 32) CACHE.remove(CACHE.keySet().iterator().next());
        future.whenComplete((image, failure) -> Platform.runLater(() -> {
            if (failure != null) {
                CACHE.remove(ref, future);
                var message = new Label("Photo unavailable");
                message.setWrapText(true);
                panel.getChildren().setAll(message);
                return;
            }
            ImageView view = new ImageView(image);
            view.setFitWidth(size);
            view.setFitHeight(size);
            view.setPreserveRatio(true);
            view.setAccessibleText("Photo of " + item.getTitle());
            panel.getChildren().setAll(view);
        }));
        return panel;
    }

    private static Image load(String ref) {
        try {
            byte[] bytes = (configuredStorage ? PhotoStorage.configured() : PhotoStorage.campus()).download(ref);
            Image image = new Image(new ByteArrayInputStream(bytes), 640, 640, true, true);
            if (image.isError()) throw new IOException("Cannot decode photo.");
            return image;
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }
}
