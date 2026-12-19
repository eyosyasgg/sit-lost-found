package core.accounts;

import core.model.Student;

import java.sql.SQLException;
import java.util.Arrays;

public class AccountService {

    private static final int MIN_PASSWORD_LENGTH = 12;
    private static final String DUPLICATE_SQL_STATE = "23505";
    private static final String DUPLICATE_MESSAGE =
            "That email or student ID is already registered.";

    private final AccountRepository repository;

    public AccountService(AccountRepository repository) {
        if (repository == null) {
            throw new IllegalArgumentException("Account repository is required.");
        }
        this.repository = repository;
    }

    /**
     * Registers a new student. Invalid input and duplicates throw
     * IllegalArgumentException with a short message that is safe to show;
     * other database errors are rethrown as SQLException. The password array
     * is always cleared.
     */
    public Student registerStudent(String fullName, String email, char[] password,
                                   String phone, String telegram, String studentId,
                                   String dormBlock, int dormNumber) throws SQLException {
        try {
            if (password == null || password.length < MIN_PASSWORD_LENGTH) {
                throw new IllegalArgumentException(
                        "Password must be at least " + MIN_PASSWORD_LENGTH + " characters.");
            }

            // A placeholder hash lets Student validate every field before the
            // slow hash runs; the real hash replaces it below.
            Student student;
            if ((dormBlock == null || dormBlock.isBlank()) && dormNumber == 0) {
                student = new Student(fullName, email, "pending", phone, telegram, studentId);
            } else {
                student = new Student(fullName, email, "pending", phone, telegram,
                        studentId, dormBlock, dormNumber);
            }
            student.setPasswordHashString(PasswordHasher.hash(password));

            try {
                repository.insertStudent(student);
            } catch (SQLException e) {
                if (DUPLICATE_SQL_STATE.equals(e.getSQLState())) {
                    throw new IllegalArgumentException(DUPLICATE_MESSAGE, e);
                }
                throw e;
            }
            return student;
        } finally {
            if (password != null) {
                Arrays.fill(password, '\0');
            }
        }
    }
}