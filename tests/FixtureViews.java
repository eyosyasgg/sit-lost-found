package tests;

import java.nio.file.Path;
import core.app.AppPorts;
import core.model.FoundItem;
import core.model.Item;
import core.model.LostItem;
import core.model.User;
import javafx.geometry.Insets;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

final class FixtureViews implements AppPorts.Views {
    @Override
    public AppPorts.Form signIn(Consumer<AppPorts.SignInRequest> submit, Runnable register) {
        TextField email = field("Email", FixtureBackend.DEMO_EMAIL);
        PasswordField password = new PasswordField();
        password.setPromptText("Demo password");
        Button action = button("Sign in", () -> {
            char[] secret = password.getText().toCharArray();
            password.clear();
            submit.accept(new AppPorts.SignInRequest(email.getText(), secret));
        });
        action.setDefaultButton(true);
        return new DemoForm("Sign in", new Label("Use the demo password “demo”."), email, password, action,
                button("Register", register));
    }

    @Override
    public AppPorts.Form register(Consumer<AppPorts.RegisterRequest> submit, Runnable cancel) {
        TextField name = field("Full name", "Another Student");
        TextField email = field("Email", "another@example.invalid");
        PasswordField password = new PasswordField();
        password.setPromptText("Demo password");
        return new DemoForm("Register", name, email, password, button("Create account", () -> {
            char[] secret = password.getText().toCharArray();
            password.clear();
            submit.accept(new AppPorts.RegisterRequest(name.getText(), email.getText(), secret,
                    "555-0101", "@another", "DEMO-2", "Off-Campus", 0));
        }), button("Cancel", cancel));
    }

    @Override
    public Parent profile(User user) {
        return panel(new Label(user.getFullName()), new Label(user.getEmail()), new Label(user.getDisplayBadge()));
    }

    @Override
    public AppPorts.Feed feed(Consumer<Item> open) {
        ListView<Item> list = new ListView<>();
        list.setCellFactory(view -> new javafx.scene.control.ListCell<>() {
            @Override
            protected void updateItem(Item item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null
                        : item.getTitle() + " · " + (item.isResolved() ? "Resolved" : "Open"));
            }
        });
        list.setPlaceholder(new Label("No reports"));
        Parent node = panel(new Label("Campus reports"), list, button("Open selected", () -> {
            Item selected = list.getSelectionModel().getSelectedItem();
            if (selected != null) {
                open.accept(selected);
            }
        }));
        return new AppPorts.Feed() {
            @Override public Parent node() { return node; }
            @Override public void setItems(List<Item> items) { list.getItems().setAll(items); }
        };
    }

    @Override
    public AppPorts.Form reportForm(User user, BiConsumer<Item, Path> save, Runnable cancel) {
        TextField title = field("Title", "Demo report");
        return new DemoForm("File a demo report", title,
                button("Save lost report", () -> save.accept(new LostItem(
                        user, title.getText(), "Demo item", "Other", "Library", null, "Today", false), null)),
                button("Save found report", () -> save.accept(new FoundItem(
                        user, title.getText(), "Demo item", "Other", "Library", null, "With finder", null), null)),
                button("Cancel", cancel));
    }

    @Override
    public Parent reportDetails(Item item, User user, Runnable resolve, Consumer<String> openPhoto) {
        VBox panel = panel(new Label(item.getTitle()), new Label(item.getStatusSummary()));
        if (item.getImageUrl() != null) {
            panel.getChildren().add(button("Open photo", () -> openPhoto.accept(item.getImageUrl())));
        }
        if (!item.isResolved()) {
            panel.getChildren().add(button("Resolve", resolve));
        }
        return panel;
    }

    private static TextField field(String prompt, String value) {
        TextField field = new TextField(value);
        field.setPromptText(prompt);
        return field;
    }

    private static Button button(String title, Runnable action) {
        Button button = new Button(title);
        button.setOnAction(event -> action.run());
        return button;
    }

    private static VBox panel(javafx.scene.Node... children) {
        VBox panel = new VBox(10, children);
        panel.setPadding(new Insets(16));
        return panel;
    }

    private static final class DemoForm implements AppPorts.Form {
        private final VBox content;
        private final Label message = new Label();

        DemoForm(String title, javafx.scene.Node... controls) {
            content = panel(new Label(title));
            content.getChildren().addAll(controls);
            message.setWrapText(true);
            content.getChildren().add(message);
        }

        @Override public Parent node() { return content; }
        @Override public void setBusy(boolean busy) { content.setDisable(busy); }
        @Override public void showMessage(String text) { message.setText(text); }
    }
}
