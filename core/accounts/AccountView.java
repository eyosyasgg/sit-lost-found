package core.accounts;

import core.model.Student;
import core.model.User;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.StackPane;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.VBox;

import java.util.function.Consumer;

public class AccountView {

    public record SignInRequest(String email, char[] password) {}

    public record RegistrationRequest(String fullName, String email, char[] password,
                                      String phoneNumber, String telegramTag,
                                      String studentId, String dormBlock, int dormNumber) {}

    private VBox form;
    private Label messageLabel;
    private javafx.scene.Node retryField;
    private boolean busy;

    public Parent signIn(Consumer<SignInRequest> onSubmit, Runnable onRegister) {
        return signIn(onSubmit, onRegister, "", "");
    }

    public Parent signIn(Consumer<SignInRequest> onSubmit, Runnable onRegister,
                         String demoEmail, String demoPassword) {
        if (onSubmit == null || onRegister == null) {
            throw new IllegalArgumentException("Sign-in callbacks are required.");
        }

        TextField email = field("Email");
        PasswordField password = passwordField();

        email.setText(demoEmail);
        password.setText(demoPassword);
        Button submit = submitButton("Sign in");
        submit.setOnAction(event -> {
            if (busy) {
                return;
            }
            if (email.getText().isBlank() || password.getText().isEmpty()) {
                showMessage("Enter your email and password.");
                focusLater(email.getText().isBlank() ? email : password);
                return;
            }
            showMessage("");
            char[] secret = password.getText().toCharArray();
            password.clear();
            onSubmit.accept(new SignInRequest(email.getText().trim(), secret));
        });

        retryField = password;
        focusLater(email);

        return buildForm(title("SIT Lost & Found"), line(demoEmail.isEmpty()
                ? "Sign in or create a Lost & Found account" : "Offline demo · Select Sign in to explore. Changes reset when you close the app."), email, password, submit, newMessage(),
                link("Create a student account", onRegister));
    }

    public Parent register(Consumer<RegistrationRequest> onSubmit, Runnable onSignIn) {
        if (onSubmit == null || onSignIn == null) {
            throw new IllegalArgumentException("Registration callbacks are required.");
        }

        TextField fullName = field("Full name");
        TextField email = field("Email");
        PasswordField password = passwordField();
        password.setPromptText("Password (at least " + AccountService.MIN_PASSWORD_LENGTH + " characters)");
        TextField phone = field("Phone number");
        TextField telegram = field("Telegram handle");
        TextField studentId = field("Student ID");
        TextField dormBlock = field("Dorm block (leave empty if off-campus)");
        TextField dormNumber = field("Room number (leave empty if off-campus)");

        Button submit = submitButton("Create account");
        submit.setOnAction(event -> {
            if (busy) {
                return;
            }
            if (password.getLength() < AccountService.MIN_PASSWORD_LENGTH) {
                showMessage("Password must be at least " + AccountService.MIN_PASSWORD_LENGTH + " characters.");
                focusLater(password);
                return;
            }
            int room = 0;
            String roomText = dormNumber.getText().trim();
            if (!roomText.isEmpty()) {
                try {
                    room = Integer.parseInt(roomText);
                } catch (NumberFormatException e) {
                    showMessage("Room number must be a whole number.");
                    focusLater(dormNumber);
                    return;
                }
            }
            char[] secret = password.getText().toCharArray();
            password.clear();
            onSubmit.accept(new RegistrationRequest(fullName.getText(), email.getText(), secret,
                    phone.getText(), telegram.getText(), studentId.getText(),
                    dormBlock.getText(), room));
        });

        retryField = password;
        focusLater(fullName);

        return buildForm(title("Create a student account"),
                line("Anyone can register. When you report an item, signed-in users can see your name, phone and Telegram."),
                fullName, email, password, phone,
                telegram, studentId, dormBlock, dormNumber, submit, newMessage(),
                link("Back to sign in", onSignIn));
    }

    public Parent profile(User user) {
        if (user == null) {
            throw new IllegalArgumentException("A user is required.");
        }
        form = null;
        messageLabel = null;
        retryField = null;

        VBox panel = new VBox(10, title(user.getFullName()),
                line(user.getDisplayBadge()),
                line(user.getFormattedContactInfo()));
        if (user instanceof Student student) {
            boolean offCampus = student.getDormBlock().equalsIgnoreCase("Off-Campus");
            panel.getChildren().add(line(offCampus ? "Residence: Off-Campus"
                    : "Dorm: " + student.getDormBlock() + ", Room " + student.getDormNumber()));
        }
        panel.setPadding(new Insets(24));
        panel.setAlignment(Pos.CENTER_LEFT);
        panel.setMaxWidth(400);
        return scrollable(panel);
    }

    private static Label line(String text) {
        Label label = new Label(text);
        label.setWrapText(true);
        return label;
    }

    public void setBusy(boolean busy) {
        this.busy = busy;
        if (form != null) {
            form.setDisable(busy);
        }
        if (!busy) {
            focusLater(retryField);
        }
    }

    public void showMessage(String message) {
        if (messageLabel != null) {
            messageLabel.setText(message == null ? "" : message);
            if (!busy) {
                focusLater(retryField);
            }
        }
    }

    private static Label title(String text) {
        Label title = new Label(text);
        title.setStyle("-fx-font-size: 22px; -fx-font-weight: bold;");
        return title;
    }

    private static TextField field(String prompt) {
        TextField field = new TextField();
        field.setPromptText(prompt);
        return field;
    }

    private static PasswordField passwordField() {
        PasswordField field = new PasswordField();
        field.setPromptText("Password");
        return field;
    }

    private static Button submitButton(String text) {
        Button button = new Button(text);
        button.setDefaultButton(true);
        button.setMaxWidth(Double.MAX_VALUE);
        return button;
    }

    private Label newMessage() {
        messageLabel = new Label();
        messageLabel.setWrapText(true);
        return messageLabel;
    }

    private Hyperlink link(String text, Runnable action) {
        Hyperlink link = new Hyperlink(text);
        link.setOnAction(event -> {
            if (!busy) {
                action.run();
            }
        });
        link.setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.ENTER) {
                link.fire();
                event.consume();
            }
        });
        return link;
    }

    private static void focusLater(javafx.scene.Node node) {
        if (node != null) {
            Platform.runLater(node::requestFocus);
        }
    }

    private Parent buildForm(javafx.scene.Node... children) {
        form = new VBox(10, children);
        form.setPadding(new Insets(24));
        form.setAlignment(Pos.CENTER_LEFT);
        form.setMaxWidth(400);
        form.setDisable(busy);
        return scrollable(form);
    }

    private static Parent scrollable(VBox panel) {
        panel.getStyleClass().add("account-card");
        panel.setMaxHeight(VBox.USE_PREF_SIZE);
        ScrollPane scroll = new ScrollPane(new StackPane(panel));
        scroll.setFitToWidth(true);
        scroll.setFitToHeight(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        return scroll;
    }
}
