package core.reports;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;

/** Limit both compressed bytes and decoded pixels before allocating a full raster. */
public record PhotoFile(String extension, byte[] bytes) {
    public static byte[] preview(Path file) throws IOException {
        return read(file).bytes();
    }

    static final int LIMIT = 5 * 1024 * 1024;

    static PhotoFile read(Path file) throws IOException {
        if (!Files.isRegularFile(file)) throw new IOException("Choose a regular file.");
        try (var input = Files.newInputStream(file)) {
            return decode(input.readNBytes(LIMIT + 1));
        }
    }

    static PhotoFile decode(byte[] bytes) throws IOException {
        if (bytes.length > LIMIT) throw new IOException("Photo exceeds 5 MB.");
        try (var input = new MemoryCacheImageInputStream(new ByteArrayInputStream(bytes))) {
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) throw new IOException("Not an image.");
            var reader = readers.next();
            try {
                String ext = switch (reader.getFormatName().toLowerCase(java.util.Locale.ROOT)) {
                    case "jpeg" -> "jpg";
                    case "png" -> "png";
                    default -> throw new IOException("Unsupported image.");
                };
                reader.setInput(input, true, true);
                int w = reader.getWidth(0), h = reader.getHeight(0);
                if (w > 8192 || h > 8192 || (long) w * h > 24_000_000) {
                    throw new IOException("Photo dimensions too large.");
                }
                // Re-encode only the pixels, discarding GPS and other file metadata.
                var options = reader.getDefaultReadParam();
                int scale = (Math.max(w, h) + 2047) / 2048;
                options.setSourceSubsampling(scale, scale, 0, 0);
                var output = new ByteArrayOutputStream();
                if (!ImageIO.write(reader.read(0, options), ext, output) || output.size() > LIMIT) {
                    throw new IOException("Could not encode photo within the size limit.");
                }
                return new PhotoFile(ext, output.toByteArray());
            } finally {
                reader.dispose();
            }
        }
    }
}
