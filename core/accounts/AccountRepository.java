package core.accounts;

import core.model.Database;
import core.model.Staff;
import core.model.Student;
import core.model.User;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Locale;
import java.util.Optional;

public class AccountRepository {

    private static final String DEFAULT_DORM_BLOCK = "Off-Campus";

    // Type, staff role and approval are left to the database defaults.
    private static final String INSERT_STUDENT_SQL =
            "INSERT INTO sit.app_users "
                    + "(id, full_name, email, password_hash, phone, telegram, "
                    + "student_id, dorm_block, dorm_number) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";

    private static final String FIND_BY_EMAIL_SQL =
            "SELECT id, user_type, full_name, email, password_hash, phone, "
                    + "telegram, student_id, dorm_block, dorm_number, "
                    + "staff_role, can_approve_retrieval "
                    + "FROM sit.app_users WHERE email = ?";

    public void insertStudent(Student student) throws SQLException {
        if (student == null) {
            throw new IllegalArgumentException("Student is required.");
        }
        try (Connection connection = Database.connect();
             PreparedStatement statement = connection.prepareStatement(INSERT_STUDENT_SQL)) {
            statement.setString(1, student.getId());
            statement.setString(2, student.getFullName());
            statement.setString(3, student.getEmail());
            statement.setString(4, student.getPasswordHashString());
            statement.setString(5, student.getPhoneNumber());
            statement.setString(6, student.getTelegramTag());
            statement.setString(7, student.getStudentId());
            statement.setString(8, student.getDormBlock());
            statement.setInt(9, student.getDormNumber());
            statement.executeUpdate();
        }
    }

    public Optional<User> findByEmail(String normalizedEmail) throws SQLException {
        if (normalizedEmail == null || normalizedEmail.isBlank()) {
            return Optional.empty();
        }
        try (Connection connection = Database.connect();
             PreparedStatement statement = connection.prepareStatement(FIND_BY_EMAIL_SQL)) {
            statement.setString(1, normalizedEmail);
            try (ResultSet row = statement.executeQuery()) {
                if (!row.next()) {
                    return Optional.empty();
                }
                return Optional.of(mapRow(row));
            }
        }
    }

    private static User mapRow(ResultSet row) throws SQLException {
        String type = row.getString("user_type");
        String normalizedType = type == null ? "" : type.trim().toUpperCase(Locale.ROOT);

        try {
            switch (normalizedType) {
                case "STUDENT": {
                    String dormBlock = row.getString("dorm_block");
                    if (dormBlock == null || dormBlock.isBlank()) {
                        dormBlock = DEFAULT_DORM_BLOCK;
                    }
                    return new Student(
                            row.getString("id"),
                            row.getString("full_name"),
                            row.getString("email"),
                            row.getString("password_hash"),
                            row.getString("phone"),
                            row.getString("telegram"),
                            row.getString("student_id"),
                            dormBlock,
                            row.getInt("dorm_number"));
                }
                case "STAFF":
                    return new Staff(
                            row.getString("id"),
                            row.getString("full_name"),
                            row.getString("email"),
                            row.getString("password_hash"),
                            row.getString("phone"),
                            row.getString("telegram"),
                            row.getString("staff_role"),
                            row.getBoolean("can_approve_retrieval"));
                default:
                    throw new SQLException("Unknown account type.");
            }
        } catch (IllegalArgumentException e) {
            throw new SQLException("Stored account record is invalid.", e);
        }
    }
}