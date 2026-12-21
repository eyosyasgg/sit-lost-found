package core.accounts;

import core.model.Student;
import core.model.User;

import java.sql.SQLException;
import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

public class AccountService {

    private static final int MIN_PASSWORD_LENGTH = 12;
    private static final String DUPLICATE_SQL_STATE = "23505";
    private static final String DUPLICATE_MESSAGE =
            "That email or student ID is already registered.";

    // Checked when no account matches, so unknown emails take as long as wrong passwords.
    private static final String DUMMY_HASH = PasswordHasher.hash("unknown-account".toCharArray());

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

    /**
     * Returns the account when the email and password match, otherwise empty.
     * An unknown email and a wrong password give the same result. The
     * password array is always cleared.
     */
    public Optional<User> signIn(String email, char[] password) throws SQLException {
        try {
            if (email == null || email.isBlank() || password == null || password.length == 0) {
                return Optional.empty();
            }

            Optional<User> found = repository.findByEmail(email.trim().toLowerCase(Locale.ROOT));
            if (found.isEmpty()) {
                PasswordHasher.verify(password, DUMMY_HASH);
                return Optional.empty();
            }

            User user = found.get();
            if (PasswordHasher.verify(password, user.getPasswordHashString())) {
                return Optional.of(user);
            }
            return Optional.empty();
        } finally {
            if (password != null) {
                Arrays.fill(password, '\0');
            }
        }
    }
}
