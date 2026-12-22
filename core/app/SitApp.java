package core.app;

import core.accounts.AccountRepository;
import core.accounts.AccountService;
import core.reports.ReportRepository;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;

public final class SitApp extends Application {
    private AppShell shell;

    @Override
    public void start(Stage stage) throws java.sql.SQLException {
        boolean demo = (getParameters() != null && getParameters().getRaw().contains("--demo"))
                || (java.nio.file.Files.notExists(core.model.Database.configPath()) && System.getenv("DB_URL") == null);
        OfflineDemo offline = demo ? new OfflineDemo() : null;
        AccountService accounts = new AccountService(demo ? offline : new AccountRepository());
        shell = new AppShell(new AccountAdapter(accounts), demo ? offline : new ReportAdapter(new ReportRepository()),
                new ViewAdapter(demo), getHostServices()::showDocument);
        stage.setTitle("SIT Campus Lost & Found" + (demo ? " — Offline demo (changes reset on exit)" : ""));
        Scene scene = new Scene(shell.node(), 880, 700);
        scene.getStylesheets().add(SitApp.class.getResource("app.css").toExternalForm());
        stage.setScene(scene);
        stage.setMinWidth(540);
        stage.setMinHeight(420);
        stage.show();
    }

    @Override
    public void stop() {
        if (shell != null) shell.close();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
