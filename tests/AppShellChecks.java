package tests;

import java.nio.file.Path;
import core.accounts.AccountView;
import core.reportui.DemoPhotos;
import core.app.AppPorts;
import javafx.scene.Scene;
import javafx.scene.control.PasswordField;
import core.app.AppShell;
import core.model.FoundItem;
import core.model.Item;
import core.model.LostItem;
import core.model.Staff;
import core.model.Student;
import core.model.User;
import javafx.application.Platform;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

public final class AppShellChecks {
    private static final Student STUDENT = FixtureBackend.STUDENT;
    private static final String PHOTO = "https://example.invalid/photo.png";

    public static void main(String[] args) throws Exception {
        checkModels();
        Platform.startup(() -> {});
        TestBackend backend = new TestBackend();
        TestViews views = new TestViews();
        try {
            fx(() -> {
                checkRegistrationView();
                checkDemoPhotos();
                return null;
            });
            AppShell shell = fx(() -> new AppShell(backend, backend, views, url -> views.openedPhoto = url));
            try {
                checkNavigation(shell, backend, views);
            } finally {
                fx(() -> { shell.close(); return null; });
            }
        } finally {
            Platform.exit();
        }
        System.out.println("Passed model, account, report, threading, and sign-out checks.");
    }

    private static void checkDemoPhotos() {
        var tiles = new java.util.HashSet<javafx.geometry.Rectangle2D>();
        for (int i = 0; i < 21; i++) {
            var item = new LostItem("sit-demo-v1-" + i, STUDENT.getId(), "Demo", "contact",
                    "Keys", "Brass", "Keys", "Lab", null, false, LocalDateTime.now(), "Today", false);
            var picture = DemoPhotos.picture(item, 68);
            require(picture != null && !picture.getImage().isError(), "Demo photo loaded");
            var area = picture.getViewport();
            require(tiles.add(area) && area.getMaxX() <= picture.getImage().getWidth()
                    && area.getMaxY() <= picture.getImage().getHeight(), "Unique demo photo in bounds");
            item.setImageUrl(PHOTO);
            require(DemoPhotos.picture(item, 68) == null, "Explicit report photo takes precedence");
        }
        require(DemoPhotos.picture(lostReport(), 68) == null, "Regular reports have no sample picture");
    }

    private static void checkRegistrationView() {
        var submitted = new java.util.ArrayList<AccountView.RegistrationRequest>();
        Parent form = new AccountView().register(submitted::add, () -> {});
        new Scene(form, 540, 420);
        form.applyCss();
        form.layout();
        PasswordField password = (PasswordField) form.lookup(".password-field");
        Button submit = (Button) form.lookup(".button");
        password.setText("too short");
        submit.fire();
        require(submitted.isEmpty(), "Short passwords must stay on the form");
        require(form.lookupAll(".label").stream().anyMatch(node ->
                node instanceof Label label && label.getText().contains("at least 12 characters")),
                "Minimum password length shown");
        password.setText("abcdefghijkl");
        submit.fire();
        require(submitted.size() == 1 && password.getText().isEmpty(), "Password submitted and cleared");
        Arrays.fill(submitted.get(0).password(), '\0');
    }

    private static void checkModels() {
        Student restored = new Student("saved-user", "Fixture", "RESTORED@example.invalid", "fixture",
                "1", "@fixture", "TEST-1", "Off-Campus", 0);
        require(restored.getId().equals("saved-user") && restored.getEmail().equals("restored@example.invalid"),
                "Reconstructed student identity");
        require(STUDENT.getDormBlock().equals("Off-Campus") && STUDENT.getDormNumber() == 0,
                "Commuter defaults");
        Item lost = lostReport();
        FoundItem found = new FoundItem(STUDENT, "Scarf", "Wool", "Clothing", "Cafeteria", null);
        require(!lost.isResolved() && !found.isResolved() && found.getDropoffLocation().equals("With finder"),
                "New report defaults");
        LocalDateTime created = LocalDateTime.of(2026, 12, 15, 18, 0);
        Item restoredReport = new LostItem("saved-report", STUDENT.getId(), STUDENT.getFullName(), "fixture",
                "Keys", "Blue tag", "Other", "Library", PHOTO, false, created, "Today", false);
        require(restoredReport.getId().equals("saved-report") && restoredReport.getCreatedAt().equals(created),
                "Report reconstruction");
        Staff general = new Staff("Unapproved Staff", "staff@example.invalid", "fixture", "1", "@fixture", "Staff");
        Staff approved = new Staff("Approved Staff", "approved@example.invalid", "fixture", "1", "@fixture", "Staff", true);
        for (User actor : new User[] { null, general, restored }) {
            try {
                restoredReport.markAsResolved(actor);
                throw new AssertionError("Unexpected resolve permission");
            } catch (SecurityException expected) {
                require(!restoredReport.isResolved(), "Denied resolve changed the report");
            }
        }
        restoredReport.markAsResolved(approved);
        restoredReport.markAsResolved(STUDENT);
        require(restoredReport.isResolved(), "Authorized and repeated resolution");
    }

    private static void checkNavigation(AppShell shell, TestBackend backend, TestViews views) throws Exception {
        char[] wrong = "wrong".toCharArray();
        fx(() -> { views.signIn.accept(new AppPorts.SignInRequest("student@example.invalid", wrong)); return null; });
        awaitFx(() -> views.form.message.contains("incorrect"));
        require(cleared(wrong), "Wrong password cleared");

        fx(() -> { views.go.run(); return null; });
        char[] duplicate = "demo".toCharArray();
        register(views, FixtureBackend.DEMO_EMAIL, duplicate);
        awaitFx(() -> views.form.message.contains("already exists"));
        require(cleared(duplicate), "Duplicate request password cleared");
        char[] fresh = "demo".toCharArray();
        register(views, "new@example.invalid", fresh);
        awaitFx(() -> views.form.message.contains("Account created"));
        require(cleared(fresh), "Registration password cleared");

        char[] good = "demo".toCharArray();
        fx(() -> { views.signIn.accept(new AppPorts.SignInRequest(FixtureBackend.DEMO_EMAIL, good)); return null; });
        awaitFx(() -> views.items != null);
        require(cleared(good), "Sign-in password cleared");
        int firstRead = backend.reads;

        click(shell, "File a report");
        Item lost = lostReport();
        TestForm reportForm = fx(() -> views.form);
        backend.failSave = true;
        fx(() -> { views.save.accept(lost, null); return null; });
        awaitFx(() -> views.form.message.contains("Could not save"));
        require(fx(() -> views.form == reportForm && !views.form.busy), "Failed save retained the form");
        backend.failSave = false;
        fx(() -> { views.save.accept(lost, null); return null; });
        awaitFx(() -> views.items != null && views.items.contains(lost));
        require(backend.reads > firstRead, "Save refreshed persisted reports");

        click(shell, "File a report");
        Item found = new FoundItem(STUDENT, "Scarf", "Wool", "Clothing", "Cafeteria", null);
        fx(() -> { views.save.accept(found, null); return null; });
        awaitFx(() -> views.items != null && views.items.containsAll(List.of(lost, found)));
        backend.gate = new CountDownLatch(1);
        backend.readStarted = new CountDownLatch(1);
        click(shell, "Browse reports");
        require(backend.readStarted.await(5, TimeUnit.SECONDS), "Refresh started");
        fx(() -> { views.open.accept(lost); return null; });
        backend.gate.countDown();
        require(fx(() -> views.photo != null), "Visible report opens during refresh");
        fx(() -> { views.photo.accept(PHOTO); views.photo.accept("file:/tmp/example"); return null; });
        require(fx(() -> PHOTO.equals(views.openedPhoto)), "Only HTTP(S) photo links reach the opener");
        require(fx(() -> status(shell).contains("invalid")), "Invalid photo link feedback");

        backend.failResolve = true;
        fx(() -> { views.resolve.run(); return null; });
        awaitFx(() -> status(shell).contains("do not have permission"));
        backend.failResolve = false;
        int readsBeforeResolve = backend.reads;
        fx(() -> { views.resolve.run(); views.resolve.run(); return null; });
        awaitFx(() -> views.items != null && status(shell).equals("Report resolved."));
        require(backend.reads > readsBeforeResolve && backend.resolves == 2, "One resolve per submission with refresh");
        require(fx(() -> views.feedCreations == 1), "Report refresh reuses the feed view for selection");

        click(shell, "Profile");
        require(fx(() -> views.profileUser == STUDENT), "Profile uses the active session");

        backend.gate = new CountDownLatch(1);
        backend.readStarted = new CountDownLatch(1);
        click(shell, "Browse reports");
        require(backend.readStarted.await(5, TimeUnit.SECONDS), "Queued read started");
        click(shell, "Sign out");
        TestForm signedOutForm = fx(() -> views.form);
        backend.gate.countDown();
        char[] another = "bad".toCharArray();
        fx(() -> { views.signIn.accept(new AppPorts.SignInRequest(FixtureBackend.DEMO_EMAIL, another)); return null; });
        awaitFx(() -> views.form.message.contains("incorrect"));
        require(fx(() -> views.form == signedOutForm && views.items == null),
                "Late feed response discarded after sign-out");
    }

    private static Item lostReport() {
        return new LostItem(STUDENT, "Keys", "Blue tag", "Other", "Library", PHOTO, "Today", false);
    }

    private static void register(TestViews views, String email, char[] password) throws Exception {
        fx(() -> {
            views.register.accept(new AppPorts.RegisterRequest("New Student", email, password,
                    "1", "@new", "TEST-2", "Off-Campus", 0));
            return null;
        });
    }

    private static void click(AppShell shell, String text) throws Exception {
        fx(() -> {
            HBox navigation = (HBox) ((BorderPane) shell.node()).getTop();
            navigation.getChildren().stream().map(Button.class::cast)
                    .filter(button -> button.getText().equals(text)).findFirst().orElseThrow().fire();
            return null;
        });
    }

    private static String status(AppShell shell) {
        Label label = (Label) ((BorderPane) shell.node()).getBottom();
        return label == null ? "" : label.getText();
    }

    private static boolean cleared(char[] password) {
        return Arrays.equals(password, new char[password.length]);
    }

    private static void awaitFx(BooleanSupplier condition) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (System.nanoTime() < deadline) {
            if (fx(condition::getAsBoolean)) {
                return;
            }
            Thread.sleep(10);
        }
        throw new AssertionError("Timed out waiting for a JavaFX callback");
    }

    private static <T> T fx(Callable<T> action) throws Exception {
        FutureTask<T> task = new FutureTask<>(action);
        Platform.runLater(task);
        return task.get(5, TimeUnit.SECONDS);
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static final class TestBackend implements AppPorts.Accounts, AppPorts.Reports {
        private final FixtureBackend backend = new FixtureBackend();
        private volatile boolean failSave;
        private volatile boolean failResolve;
        private volatile int reads;
        private volatile int resolves;
        private volatile CountDownLatch gate;
        private volatile CountDownLatch readStarted;

        @Override
        public Optional<User> signIn(String email, char[] password) {
            return backend.signIn(email, password);
        }

        @Override
        public void registerStudent(String fullName, String email, char[] password, String phone,
                                    String telegram, String studentId, String dormBlock, int dormNumber)
                throws SQLException {
            backend.registerStudent(fullName, email, password, phone, telegram, studentId, dormBlock, dormNumber);
        }

        @Override
        public List<Item> findAll() throws SQLException {
            List<Item> items = backend.findAll();
            reads++;
            if (gate != null) {
                readStarted.countDown();
                try {
                    if (!gate.await(5, TimeUnit.SECONDS)) {
                        throw new SQLException("Timed out waiting for test");
                    }
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw new SQLException("Interrupted", interrupted);
                }
            }
            return items;
        }

        @Override
        public void insert(Item report, Path file) throws SQLException {
            if (failSave) {
                throw new SQLException("Fixture insert failed");
            }
            backend.insert(report, file);
        }

        @Override
        public Item resolve(String id, User actor) {
            resolves++;
            if (failResolve) {
                throw new SecurityException("Fixture denied this resolution");
            }
            return backend.resolve(id, actor);
        }
    }

    private static final class TestViews implements AppPorts.Views {
        private TestForm form;
        private List<Item> items;
        private Consumer<AppPorts.SignInRequest> signIn;
        private Consumer<AppPorts.RegisterRequest> register;
        private Consumer<Item> open;
        private BiConsumer<Item, Path> save;
        private Consumer<String> photo;
        private Runnable go;
        private Runnable resolve;
        private User profileUser;
        private String openedPhoto;
        private int feedCreations;

        @Override
        public AppPorts.Form signIn(Consumer<AppPorts.SignInRequest> submit, Runnable register) {
            signIn = submit;
            go = register;
            items = null;
            return form = new TestForm();
        }

        @Override
        public AppPorts.Form register(Consumer<AppPorts.RegisterRequest> submit, Runnable cancel) {
            register = submit;
            return form = new TestForm();
        }

        @Override
        public Parent profile(User user) {
            profileUser = user;
            return new VBox();
        }

        @Override
        public AppPorts.Feed feed(Consumer<Item> openReport) {
            open = openReport;
            items = null;
            feedCreations++;
            return new AppPorts.Feed() {
                private final Parent node = new VBox();
                @Override public Parent node() { return node; }
                @Override public void setItems(List<Item> reports) {
                    require(Platform.isFxApplicationThread(), "Feed updated from worker thread");
                    items = reports;
                }
            };
        }

        @Override
        public AppPorts.Form reportForm(User user, BiConsumer<Item, Path> saveReport, Runnable cancel) {
            require(user == STUDENT, "Report form actor");
            save = saveReport;
            return form = new TestForm();
        }

        @Override
        public Parent reportDetails(Item item, User user, Runnable resolveReport, Consumer<String> openPhoto) {
            require(user == STUDENT, "Report details actor");
            resolve = resolveReport;
            photo = openPhoto;
            return new VBox();
        }
    }

    private static final class TestForm implements AppPorts.Form {
        private String message = "";
        private boolean busy;

        @Override public Parent node() { return new VBox(); }
        @Override public void setBusy(boolean value) { busy = value; }
        @Override public void showMessage(String text) { message = text; }
    }
}
