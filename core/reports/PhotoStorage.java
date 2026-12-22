package core.reports;

import core.model.Database;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.Duration;
import java.util.Properties;
import java.util.regex.Pattern;

/** Only opaque references are stored in reports. Never request a user-supplied URL here. */
public final class PhotoStorage {
    private static final String PREFIX = "sit-photo:";
    private static final Pattern NAME = Pattern.compile("[0-9a-f]{8}-(?:[0-9a-f]{4}-){3}[0-9a-f]{12}[.](jpg|png)");
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
    private final String base;
    private final String key;

    private PhotoStorage(String url, String key) {
        base = url + "/storage/v1/object/";
        this.key = key;
    }

    public static PhotoStorage configured() throws IOException {
        Properties p = new Properties();
        if (Files.exists(Database.configPath())) {
            try (var in = Files.newBufferedReader(Database.configPath())) { p.load(in); }
        }
        String url = System.getenv().getOrDefault("SUPABASE_URL", p.getProperty("SUPABASE_URL", "")).trim();
        String key = System.getenv().getOrDefault("SUPABASE_PUBLISHABLE_KEY",
                p.getProperty("SUPABASE_PUBLISHABLE_KEY", "")).trim();
        if (!url.matches("https://[a-z0-9]+[.]supabase[.]co/?") || !key.startsWith("sb_publishable_")) {
            throw new IOException("Missing Supabase Storage settings.");
        }
        return new PhotoStorage(url.replaceFirst("/$", ""), key);
    }

    public static boolean isPhoto(String ref) {
        return ref != null && ref.startsWith(PREFIX) && NAME.matcher(ref.substring(PREFIX.length())).matches();
    }

    private HttpRequest.Builder request(String ref, boolean read) {
        if (!isPhoto(ref)) throw new IllegalArgumentException("Invalid photo reference");
        String name = ref.substring(PREFIX.length());
        return HttpRequest.newBuilder(URI.create(base + (read ? "authenticated/" : "") + "sit-report-photos/" + name))
                .timeout(Duration.ofSeconds(25)).header("apikey", key).header("x-sit-photo", name);
    }

    private static <T> T send(HttpRequest request, HttpResponse.BodyHandler<T> handler) throws IOException {
        try {
            var response = HTTP.send(request, handler);
            if (response.statusCode() / 100 != 2) throw new IOException("Storage HTTP " + response.statusCode());
            return response.body();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Photo transfer interrupted.", e);
        }
    }

    public String upload(Path path) throws IOException, SQLException {
        return upload(path, PhotoStorage::reserveJdbc);
    }

    private static String reserveJdbc(String extension) throws SQLException {
        try (var c = Database.connect(); var stmt = c.prepareStatement("SELECT sit.reserve_photo(?)")) {
            stmt.setString(1, extension);
            try (var row = stmt.executeQuery()) {
                if (!row.next()) throw new SQLException("No upload reserved.");
                return row.getString(1);
            }
        }
    }

    @FunctionalInterface
    public interface Reservation {
        String reserve(String extension) throws SQLException;
    }

    public static final String CAMPUS_URL = "https://lydcotjjoxehplwcntrr.supabase.co";

    public static PhotoStorage campus() {
        return new PhotoStorage(CAMPUS_URL, "sb_publishable_8VuIZIwru8TZPPI4Q3boPw_uMUgI3ZA");
    }

    public String upload(Path path, Reservation reservation) throws IOException, SQLException {
        PhotoFile file = PhotoFile.read(path);
        String ref = PREFIX + reservation.reserve(file.extension());
        var req = request(ref, false).header("Content-Type", file.extension().equals("jpg") ? "image/jpeg" : "image/png")
                .POST(HttpRequest.BodyPublishers.ofByteArray(file.bytes())).build();
        send(req, HttpResponse.BodyHandlers.discarding());
        return ref;
    }

    public byte[] download(String ref) throws IOException {
        byte[] bytes = send(request(ref, true).GET().build(), HttpResponse.BodyHandlers.ofByteArray());
        if (bytes.length > PhotoFile.LIMIT) throw new IOException("Photo too large.");
        return bytes;
    }

    public void discardPending(String ref) throws IOException {
        send(request(ref, false).DELETE().build(), HttpResponse.BodyHandlers.discarding());
    }
}
