package core.app;

import com.google.gson.*;
import core.model.*;
import core.reports.PhotoStorage;
import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.*;
import java.util.*;

final class CampusApi implements AppPorts.Accounts, AppPorts.Reports {
    // Public anon JWT for the legacy gateway. The user's session is separate.
    private static final String ANON = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6Imx5ZGNvdGpqb3hlaHBsd2NudHJyIiwicm9sZSI6ImFub24iLCJpYXQiOjE3OTYxMDE3MDcsImV4cCI6MjExMTY3NzcwN30.2c77Z9CSZCoUddgvpDqfFzTJHP2nwINxBIwIZuxg8OU";
    private static final Gson JSON = new Gson();
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private String session;

    private JsonObject call(String action, Map<String, ?> fields) throws SQLException {
        JsonObject payload = JSON.toJsonTree(fields).getAsJsonObject();
        payload.addProperty("action", action);
        var request = HttpRequest.newBuilder(URI.create(PhotoStorage.CAMPUS_URL + "/functions/v1/sit-api"))
                .timeout(Duration.ofSeconds(30)).header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + ANON).header("apikey", ANON)
                .POST(HttpRequest.BodyPublishers.ofString(payload.toString()));
        if (session != null) request.header("x-sit-session", session);
        try {
            var response = http.send(request.build(), HttpResponse.BodyHandlers.ofString());
            return switch (response.statusCode()) {
                case 200 -> JsonParser.parseString(response.body()).getAsJsonObject();
                case 400, 413 -> throw new IllegalArgumentException("Check the submitted fields.");
                case 401 -> throw new SQLException("Sign in again.", "28000");
                case 403 -> throw new SecurityException("Permission denied.");
                case 409 -> throw new SQLException("Duplicate account.", "23505");
                case 429 -> throw new SQLException("Too many requests.", "S0429");
                default -> throw new SQLException("Campus service unavailable.", "08001");
            };
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new SQLException(e);
        } catch (IOException | JsonParseException e) {
            throw new SQLException("Campus connection failed.", "08001", e);
        }
    }

    static User decodeAccount(JsonElement json) {
        return JSON.fromJson(json, Account.class).model();
    }

    static Item decodeReport(JsonElement json) {
        return JSON.fromJson(json, Report.class).model();
    }

    private record Account(String id, String full_name, String email, String phone, String telegram,
                           String user_type, String staff_role, boolean can_approve_retrieval,
                           String student_id, String dorm_block, Integer dorm_number) {
        User model() {
            return switch (user_type) {
                case "STAFF" -> new Staff(id, full_name, email, "server-managed", phone, telegram,
                        staff_role, can_approve_retrieval);
                case "STUDENT" -> new Student(id, full_name, email, "server-managed", phone, telegram,
                        student_id, dorm_block, dorm_number);
                default -> throw new IllegalArgumentException("Unknown account type");
            };
        }
    }

    @Override
    public Optional<User> signIn(String email, char[] password) throws SQLException {
        try {
            var response = call("login", Map.of("email", email, "password", new String(password)));
            User user = decodeAccount(response.get("account"));
            session = response.get("token").getAsString();
            return Optional.of(user);
        } catch (SQLException e) {
            if ("28000".equals(e.getSQLState())) return Optional.empty();
            throw e;
        }
    }

    @Override
    public void signOut() {
        if (session == null) return;
        try {
            call("logout", Map.of());
        } catch (SQLException ignored) {
            // If offline, discard the local session. The server enforces expiry.
        } finally {
            session = null;
        }
    }

    @Override
    public void registerStudent(String name, String email, char[] password, String phone, String telegram,
                                String studentId, String block, int room) throws SQLException {
        call("register", Map.of("full_name", name, "email", email, "password", new String(password),
                "phone", phone, "telegram", telegram, "student_id", studentId,
                "dorm_block", Objects.toString(block, ""), "dorm_number", room));
    }

    private record Report(String id, String reporter_id, String reporter_name, String reporter_contact_info,
                          String report_type, String title, String description, String category_tag,
                          String location, String image_url, boolean resolved, String created_at,
                          String last_seen_time, Boolean urgent, String dropoff_location, String verification_question) {
        Item model() {
            LocalDateTime created = LocalDateTime.parse(created_at);
            return switch (report_type) {
                case "LOST" -> new LostItem(id, reporter_id, reporter_name, reporter_contact_info, title,
                        description, category_tag, location, image_url, resolved, created, last_seen_time, urgent);
                case "FOUND" -> new FoundItem(id, reporter_id, reporter_name, reporter_contact_info, title,
                        description, category_tag, location, image_url, resolved, created, dropoff_location, verification_question);
                default -> throw new IllegalArgumentException("Unknown report type");
            };
        }
    }

    @Override
    public List<Item> findAll() throws SQLException {
        List<Item> items = new ArrayList<>();
        while (true) {
            var page = call("feed", Map.of("offset", items.size())).getAsJsonArray("items");
            for (var row : page) items.add(decodeReport(row));
            if (page.size() < 100) return items;
        }
    }

    @Override
    public void insert(Item item, Path file) throws SQLException {
        Map<String, Object> data = new HashMap<>();
        data.put("report_type", item.getReportType());
        data.put("title", item.getTitle());
        data.put("description", item.getDescription());
        data.put("category_tag", item.getCategoryTag());
        data.put("location", item.getLocation());
        if (item instanceof LostItem lost) {
            data.put("urgent", lost.isUrgent());
            data.put("last_seen_time", lost.getLastSeenTime());
        } else if (item instanceof FoundItem found) {
            data.put("dropoff_location", found.getDropoffLocation());
            data.put("verification_question", found.getVerificationQuestion());
        }
        PhotoStorage storage = PhotoStorage.campus();
        String ref = item.getImageUrl();
        if (file != null) {
            try {
                ref = storage.upload(file, ext -> call("reserve", Map.of("extension", ext)).get("path").getAsString());
            } catch (IOException e) {
                throw new ReportAdapter.PhotoFailure(e);
            }
        }
        data.put("image_url", ref);
        try {
            call("insert", data);
        } catch (SQLException | RuntimeException failure) {
            if (file != null) {
                try { storage.discardPending(ref); }
                catch (IOException e) { failure.addSuppressed(e); }
            }
            throw failure;
        }
    }

    @Override
    public Item resolve(String id, User actor) throws SQLException {
        // The server derives the actor from the session, never from the submitted model.
        return decodeReport(call("resolve", Map.of("id", id)));
    }
}
