package tests;

import java.nio.file.Path;
import core.app.AppPorts;
import core.model.Item;
import core.model.Student;
import core.model.User;
import javafx.application.Platform;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

final class FixtureBackend implements AppPorts.Accounts, AppPorts.Reports {
    static final String DEMO_EMAIL = "student@example.invalid";
    static final String DEMO_PASSWORD = "demo";
    static final Student STUDENT = new Student(
            "Demo Student", DEMO_EMAIL, "fixture only", "555-0100", "@example", "DEMO-1");
    private final List<Item> reports = new ArrayList<>();
    private Student registered;

    @Override
    public Optional<User> signIn(String email, char[] password) {
        requireBackgroundThread();
        if (!Arrays.equals(password, DEMO_PASSWORD.toCharArray())) {
            return Optional.empty();
        }
        if (STUDENT.getEmail().equalsIgnoreCase(email.trim())) {
            return Optional.of(STUDENT);
        }
        if (registered != null && registered.getEmail().equalsIgnoreCase(email.trim())) {
            return Optional.of(registered);
        }
        return Optional.empty();
    }

    @Override
    public void registerStudent(String fullName, String email, char[] password,
                                String phone, String telegram, String studentId,
                                String dormBlock, int dormNumber) throws SQLException {
        requireBackgroundThread();
        if (STUDENT.getEmail().equalsIgnoreCase(email.trim())
                || (registered != null && registered.getEmail().equalsIgnoreCase(email.trim()))) {
            throw new SQLException("Duplicate fixture account", "23505");
        }
        if (!Arrays.equals(password, DEMO_PASSWORD.toCharArray())) {
            throw new IllegalArgumentException("Use the demo password with this fixture");
        }
        registered = new Student(fullName, email, "fixture only", phone, telegram, studentId, dormBlock, dormNumber);
    }

    @Override
    public List<Item> findAll() {
        requireBackgroundThread();
        return List.copyOf(reports);
    }

    @Override
    public void insert(Item report, Path file) {
        requireBackgroundThread();
        reports.add(report);
    }

    @Override
    public Item resolve(String id, User actor) {
        requireBackgroundThread();
        Item report = reports.stream().filter(item -> item.getId().equals(id)).findFirst().orElseThrow();
        report.markAsResolved(actor);
        return report;
    }

    private static void requireBackgroundThread() {
        if (Platform.isFxApplicationThread()) {
            throw new AssertionError("Backend called on the JavaFX thread");
        }
    }
}
