package core.app;

import java.nio.file.Path;
import core.model.Item;
import core.model.User;
import javafx.scene.Parent;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/** Contracts between app navigation and the feature views and services. */
public final class AppPorts {
    private AppPorts() {}

    // Submitting transfers ownership of the mutable password array to the app.
    public record SignInRequest(String email, char[] password) {}

    public record RegisterRequest(String fullName, String email, char[] password,
                                  String phone, String telegram, String studentId,
                                  String dormBlock, int dormNumber) {}

    public interface Accounts {
        default void signOut() {}

        Optional<User> signIn(String email, char[] password) throws SQLException;

        void registerStudent(String fullName, String email, char[] password,
                             String phone, String telegram, String studentId,
                             String dormBlock, int dormNumber) throws SQLException;
    }

    public interface Reports {
        List<Item> findAll() throws SQLException;

        void insert(Item report, Path file) throws SQLException;

        Item resolve(String id, User actor) throws SQLException;
    }

    public interface Views {
        Form signIn(Consumer<SignInRequest> submit, Runnable register);

        Form register(Consumer<RegisterRequest> submit, Runnable cancel);

        Parent profile(User user);

        Feed feed(Consumer<Item> open);

        Form reportForm(User user, BiConsumer<Item, Path> save, Runnable cancel);

        Parent reportDetails(Item item, User user, Runnable resolve, Consumer<String> openPhoto);
    }

    public interface Form {
        Parent node();

        void setBusy(boolean busy);

        void showMessage(String message);
    }

    public interface Feed {
        Parent node();

        void setItems(List<Item> items);
    }
}
