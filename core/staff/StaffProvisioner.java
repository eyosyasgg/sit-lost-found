package core.staff;

import core.accounts.PasswordHasher;
import core.model.Database;
import core.model.Staff;

import java.io.Console;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.Locale;

public final class StaffProvisioner {

    private static final String INSERT_SQL =
            "INSERT INTO sit.app_users ("
            + "id, user_type, full_name, email, password_hash, "
            + "phone, telegram, student_id, dorm_block, "
            + "dorm_number, staff_role, can_approve_retrieval"
            + ") VALUES (?, 'STAFF', ?, ?, ?, ?, ?, "
            + "NULL, NULL, NULL, ?, ?)";

    private StaffProvisioner() {
    }

    public static void main(String[] args) {

        Console console = System.console();

        // Require an interactive terminal.
        if (console == null) {
            System.err.println(
                    "Error: Run StaffProvisioner from an interactive terminal."
            );
            return;
        }

        try {
            createStaff(console);

        } catch (SQLException e) {

            if ("23505".equals(e.getSQLState())) {
                System.err.println(
                        "A staff account with that email already exists."
                );
            } else if (e.getSQLState() != null) {
                System.err.println(
                        "Database operation failed. SQLSTATE: "
                        + e.getSQLState()
                );
            } else {
                System.err.println("Database operation failed.");
            }

        } catch (IllegalArgumentException | IllegalStateException e) {
            System.err.println("Error: " + e.getMessage());
        }
    }

    private static void createStaff(Console console)
            throws SQLException {

        // Collect staff information.
        String fullName = readRequired(console, "Full name");

        String email = readRequired(console, "Email")
                .toLowerCase(Locale.ROOT);

        if (!email.contains("@")) {
            throw new IllegalArgumentException(
                    "Please enter a valid email address."
            );
        }

        String phone = readRequired(console, "Phone number");

        String telegram = readRequired(console, "Telegram username");

        String staffRole = readRequired(console, "Staff role");

        // Approval defaults to false.
        boolean canApprove = readApprovalChoice(console);

        // Read and confirm the password without displaying it.
        char[] password = console.readPassword("Password: ");

        if (password == null) {
            throw new IllegalStateException("Password input was cancelled.");
        }

        char[] confirmation = null;
        String passwordHash;

        try {
            confirmation = console.readPassword("Confirm password: ");

            if (confirmation == null) {
                throw new IllegalStateException(
                        "Password confirmation was cancelled."
                );
            }

            if (password.length == 0) {
                throw new IllegalArgumentException(
                        "Password cannot be empty."
                );
            }

            if (!Arrays.equals(password, confirmation)) {
                throw new IllegalArgumentException(
                        "The passwords do not match."
                );
            }

            // Store only the password hash.
            passwordHash = PasswordHasher.hash(password);

        } finally {
            // Clear both password arrays.
            Arrays.fill(password, '\0');

            if (confirmation != null) {
                Arrays.fill(confirmation, '\0');
            }
        }

        // Construct the Staff object.
        Staff staff = new Staff(
                fullName,
                email,
                passwordHash,
                phone,
                telegram,
                staffRole,
                canApprove
        );

        // Save the staff account.
        insertStaff(staff);

        console.printf("Staff account created successfully.%n");
    }

    private static String readRequired(
            Console console, String prompt) {

        while (true) {

            String value = console.readLine("%s: ", prompt);

            if (value == null) {
                throw new IllegalStateException(
                        "Input ended unexpectedly."
                );
            }

            value = value.trim();

            if (!value.isBlank()) {
                return value;
            }

            console.printf("%s is required.%n", prompt);
        }
    }

    private static boolean readApprovalChoice(Console console) {

        while (true) {

            String answer = console.readLine(
                    "Can approve retrieval? (y/N): "
            );

            if (answer == null || answer.isBlank()) {
                return false;
            }

            answer = answer.trim().toLowerCase(Locale.ROOT);

            if (answer.equals("y") || answer.equals("yes")) {
                return true;
            }

            if (answer.equals("n") || answer.equals("no")) {
                return false;
            }

            console.printf("Please enter yes or no.%n");
        }
    }

    private static void insertStaff(Staff staff)
            throws SQLException {

        try (Connection connection = Database.connect();
             PreparedStatement statement =
                     connection.prepareStatement(INSERT_SQL)) {

            statement.setString(1, staff.getId());
            statement.setString(2, staff.getFullName());
            statement.setString(3, staff.getEmail());
            statement.setString(
                    4, staff.getPasswordHashString()
            );
            statement.setString(5, staff.getPhoneNumber());
            statement.setString(6, staff.getTelegramTag());
            statement.setString(7, staff.getStaffRole());
            statement.setBoolean(
                    8, staff.canApproveRetrieval()
            );

            statement.executeUpdate();
        }
    }
}
