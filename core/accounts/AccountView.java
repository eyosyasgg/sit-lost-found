package core.accounts;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;

import java.util.function.Consumer;

public class AccountView {

    public record SignInRequest(String email, char[] password) {}

    private TextField emailField;
    private PasswordField passwordField;
    private Button submitButton;
    private Hyperlink registerLink;
    private Label messageLabel;
    private boolean busy;

    public Parent signIn(Consumer<SignInRequest> onSubmit, Runnable onRegister) {
        if (onSubmit == null || onRegister == null) {
            throw new IllegalArgumentException("Sign-in callbacks are required.");
        }

        Label title = new Label("Sign in");
        title.setStyle("-fx-font-size: 22px; -fx-font-weight: bold;");

        emailField = new TextField();
        emailField.setPromptText("Email");

        passwordField = new PasswordField();
        passwordField.setPromptText("Password");

        submitButton = new Button("Sign in");
        submitButton.setDefaultButton(true);
        submitButton.setMaxWidth(Double.MAX_VALUE);
        submitButton.setOnAction(event -> {
            if (busy) {
                return;
            }
            char[] password = passwordField.getText().toCharArray();
            passwordField.clear();
            onSubmit.accept(new SignInRequest(emailField.getText().trim(), password));
        });

        messageLabel = new Label();
        messageLabel.setWrapText(true);

        registerLink = new Hyperlink("Create a student account");
        registerLink.setOnAction(event -> {
            if (!busy) {
                onRegister.run();
            }
        });

        VBox form = new VBox(10, title, emailField, passwordField, submitButton, messageLabel, registerLink);
        form.setPadding(new Insets(24));
        form.setAlignment(Pos.CENTER_LEFT);
        form.setMaxWidth(360);
        setBusy(busy);
        return form;
    }

    public void setBusy(boolean busy) {
        this.busy = busy;
        if (submitButton != null) {
            emailField.setDisable(busy);
            passwordField.setDisable(busy);
            submitButton.setDisable(busy);
            registerLink.setDisable(busy);
        }
    }

    public void showMessage(String message) {
        if (messageLabel != null) {
            messageLabel.setText(message == null ? "" : message);
        }
    }
}
