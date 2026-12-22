package core.app;

import core.app.AppPorts.Accounts;
import core.app.AppPorts.Feed;
import core.app.AppPorts.Form;
import core.app.AppPorts.Reports;
import core.app.AppPorts.Views;
import core.model.Item;
import core.model.User;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;

import java.net.URI;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/** Owns the session, screen transitions and background work on the JavaFX application thread. */
public final class AppShell implements AutoCloseable {
    private final Accounts accounts;
    private final Reports reports;
    private final Views views;
    private final Consumer<String> photoOpener;
    private final ExecutorService worker = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "sit-database");
        thread.setDaemon(true);
        return thread;
    });

    private final BorderPane root = new BorderPane();
    private final Label status = new Label();
    private Form displayedForm;
    private Feed sessionFeed;
    private User user;
    private long session;
    private long screen;
    private boolean busy;
    private boolean closed;

    public AppShell(Accounts accounts, Reports reports, Views views, Consumer<String> photoOpener) {
        this.accounts = accounts;
        this.reports = reports;
        this.views = views;
        this.photoOpener = photoOpener;

        root.setPadding(new Insets(16));
        status.setWrapText(true);
        BorderPane.setMargin(status, new Insets(12, 0, 0, 0));
        signIn("");
    }

    public Parent node() {
        return root;
    }

    private long nextScreen() {
        busy = false;
        displayedForm = null;
        status.setText("");
        root.setBottom(null);
        return ++screen;
    }

    private boolean current(long origin) {
        return !closed && origin == screen;
    }

    private boolean available(long origin) {
        return current(origin) && !busy;
    }

    private void signIn(String message) {
        if (user != null) worker.execute(accounts::signOut);
        user = null;
        sessionFeed = null;
        session++;
        long origin = nextScreen();
        root.setTop(null);
        Form form = views.signIn(request -> {
            char[] password = request.password();
            if (!available(origin)) {
                Arrays.fill(password, '\0');
                return;
            }
            setFormBusy(true);
            submit(origin, () -> {
                try {
                    return accounts.signIn(request.email(), password);
                } finally {
                    Arrays.fill(password, '\0');
                }
            }, result -> {
                if (result.isPresent()) {
                    user = result.orElseThrow();
                    setNavigation();
                    showFeed("");
                } else {
                    showFormResult("Email or password is incorrect.");
                }
            }, failure -> showFormResult(failure instanceof IllegalArgumentException
                    ? "Check your email and password." : "Sign-in failed. Check your connection and try again."));
        }, () -> {
            if (available(origin)) {
                register();
            }
        });
        displayedForm = form;
        root.setCenter(form.node());
        form.showMessage(message);
    }

    private void register() {
        long origin = nextScreen();
        Form form = views.register(request -> {
            char[] password = request.password();
            if (!available(origin)) {
                Arrays.fill(password, '\0');
                return;
            }
            setFormBusy(true);
            submit(origin, () -> {
                try {
                    accounts.registerStudent(request.fullName(), request.email(), password, request.phone(),
                            request.telegram(), request.studentId(), request.dormBlock(), request.dormNumber());
                    return null;
                } finally {
                    Arrays.fill(password, '\0');
                }
            }, ignored -> signIn("Account created. You can now sign in."),
                    failure -> showFormResult(registrationMessage(failure)));
        }, () -> {
            if (available(origin)) {
                signIn("");
            }
        });
        displayedForm = form;
        root.setCenter(form.node());
    }

    private static String registrationMessage(Exception failure) {
        Throwable cause = failure instanceof IllegalArgumentException ? failure.getCause() : failure;
        if (cause instanceof SQLException sql && "23505".equals(sql.getSQLState())) {
            return "An account with that email or student ID already exists.";
        }
        if (failure instanceof IllegalArgumentException) {
            return "Check the registration fields and try again.";
        }
        return "Registration failed. Try again.";
    }

    private void setNavigation() {
        HBox navigation = new HBox(8,
                button("Browse reports", () -> showFeed("")),
                button("File a report", this::reportForm),
                button("Profile", this::profile),
                button("Sign out", () -> signIn("")));
        navigation.setPadding(new Insets(0, 0, 12, 0));
        root.setTop(navigation);
    }

    private static Button button(String label, Runnable action) {
        Button button = new Button(label);
        button.setOnAction(event -> action.run());
        return button;
    }

    private void showFeed(String message) {
        long origin = nextScreen();
        if (sessionFeed == null) {
            long originSession = session;
            sessionFeed = views.feed(item -> {
                // Opening a visible row supersedes an in-flight refresh via nextScreen().
                if (!closed && session == originSession && root.getCenter() == sessionFeed.node()) {
                    details(item);
                }
            });
        }
        Feed feed = sessionFeed;
        root.setCenter(feed.node());
        showStatus(message.isEmpty() ? "Loading reports…" : message + " Refreshing reports…");
        submit(origin, reports::findAll, items -> {
            feed.setItems(items);
            showStatus(message);
        }, failure -> showStatus((message.isEmpty() ? "" : message + " ")
                + "Could not load reports. Select Browse reports to retry."));
    }

    private void reportForm() {
        long origin = nextScreen();
        Form form = views.reportForm(user, (item, file) -> {
            if (!available(origin)) {
                return;
            }
            setFormBusy(true);
            submit(origin, () -> {
                reports.insert(item, file);
                return null;
            }, ignored -> showFeed("Report saved."),
                    failure -> showFormResult(failure instanceof ReportAdapter.PhotoFailure
                            ? "Photo upload failed. Check your connection or choose a JPEG or PNG up to 5 MB."
                            : "Could not save your report. Try again."));
        }, () -> {
            if (available(origin)) {
                showFeed("");
            }
        });
        displayedForm = form;
        root.setCenter(form.node());
    }

    private void details(Item item) {
        long origin = nextScreen();
        User actor = user;
        root.setCenter(views.reportDetails(item, actor, () -> {
            if (!available(origin)) {
                return;
            }
            showStatus("Resolving report…");
            submit(origin, () -> reports.resolve(item.getId(), actor), updated -> showFeed("Report resolved."),
                    failure -> showStatus(failure instanceof SecurityException
                            ? "You do not have permission to resolve this report."
                            : "Could not resolve the report. Try again."));
        }, url -> {
            if (current(origin)) {
                openPhoto(url);
            }
        }));
    }

    private void openPhoto(String url) {
        if (url != null) {
            try {
                URI uri = URI.create(url.trim());
                String scheme = uri.getScheme();
                if (uri.getHost() != null
                        && ("https".equalsIgnoreCase(scheme) || "http".equalsIgnoreCase(scheme))) {
                    photoOpener.accept(uri.toASCIIString());
                    return;
                }
            } catch (IllegalArgumentException ignored) {
                // Show a user-visible message for an invalid address.
            }
        }
        showStatus("This photo link is invalid.");
    }

    private void profile() {
        nextScreen();
        root.setCenter(views.profile(user));
    }

    private void setFormBusy(boolean value) {
        displayedForm.setBusy(value);
    }

    private void showFormResult(String message) {
        setFormBusy(false);
        displayedForm.showMessage(message);
    }

    private void showStatus(String message) {
        status.setText(message);
        root.setBottom(message.isEmpty() ? null : status);
    }

    private <T> void submit(long origin, Operation<T> operation, Consumer<T> onSuccess,
                            Consumer<Exception> onFailure) {
        busy = true;
        worker.execute(() -> {
            try {
                T result = operation.run();
                Platform.runLater(() -> {
                    if (current(origin)) {
                        busy = false;
                        onSuccess.accept(result);
                    }
                });
            } catch (Exception failure) {
                Platform.runLater(() -> {
                    if (current(origin)) {
                        busy = false;
                        if (failure instanceof SQLException sql && "28000".equals(sql.getSQLState())) {
                            signIn("Session expired. Please sign in again.");
                        } else if (failure instanceof SQLException sql && "S0429".equals(sql.getSQLState())) {
                            String message = "Too many requests. Try again in 10 minutes.";
                            if (displayedForm != null) showFormResult(message);
                            else showStatus(message);
                        } else {
                            onFailure.accept(failure);
                        }
                    }
                });
            }
        });
    }

    @Override
    public void close() {
        closed = true;
        if (user != null) worker.execute(accounts::signOut);
        user = null;
        sessionFeed = null;
        worker.shutdown();
    }

    @FunctionalInterface
    private interface Operation<T> {
        T run() throws SQLException;
    }
}
