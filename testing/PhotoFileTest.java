package core.reports;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import javax.imageio.ImageIO;

public final class PhotoFileTest {
    private static void reject(byte[] data) {
        try {
            PhotoFile.decode(data);
            throw new AssertionError("Invalid photo accepted");
        } catch (IOException expected) {
            // The caller can keep the form and offer another selection.
        }
    }

    public static void main(String[] args) throws IOException {
        for (String type : new String[]{"jpg", "png"}) {
            var image = new BufferedImage(2400, 300, BufferedImage.TYPE_INT_RGB);
            var out = new ByteArrayOutputStream();
            ImageIO.write(image, type, out);
            var result = PhotoFile.decode(out.toByteArray());
            assert result.extension().equals(type);
            assert ImageIO.read(new java.io.ByteArrayInputStream(result.bytes())).getWidth() <= 2048;
        }
        reject(new byte[PhotoFile.LIMIT + 1]);
        reject(new byte[]{1, 2, 3});
        assert PhotoStorage.isPhoto("sit-photo:4a71e72e-81d7-4030-841e-15af24820d76.png");
        assert !PhotoStorage.isPhoto("sit-photo:../other-bucket/secret.jpg");
        assert !PhotoStorage.isPhoto("https://example.org/image.jpg");
        System.out.println("photo validation tests passed");
    }
}
