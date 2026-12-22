package core.reportui;

import core.model.Item;
import javafx.geometry.Rectangle2D;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.shape.Rectangle;

/** Local illustrations for the 21 seeded reports, in row-major order. */
public final class DemoPhotos {
    private static final String PREFIX = "sit-demo-v1-";
    private static final int TILE = 256;

    private DemoPhotos() {}

    private static class Sheet {
        static final Image IMAGE = new Image(DemoPhotos.class.getResource("demo-items.png").toExternalForm());
    }

    public static ImageView picture(Item item, int size) {
        String id = item.getId();
        if (!id.startsWith(PREFIX) || (item.getImageUrl() != null && !item.getImageUrl().isBlank())) {
            return null;
        }
        String suffix = id.substring(PREFIX.length());
        if (!suffix.matches("[0-9]|1[0-9]|20")) return null;
        int index = Integer.parseInt(suffix);
        ImageView view = new ImageView(Sheet.IMAGE);
        // Inset the edges to exclude the seams between neighboring pictures.
        view.setViewport(new Rectangle2D(index % 4 * TILE + 3, index / 4 * TILE + 3, TILE - 6, TILE - 6));
        view.setFitWidth(size);
        view.setFitHeight(size);
        view.setSmooth(true);
        Rectangle clip = new Rectangle(size, size);
        clip.setArcWidth(14);
        clip.setArcHeight(14);
        view.setClip(clip);
        view.setAccessibleText("Sample picture of " + item.getTitle());
        return view;
    }
}
