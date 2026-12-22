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
    public void start(Stage stage) {
        AccountService accounts = new AccountService(new AccountRepository());
        shell = new AppShell(new AccountAdapter(accounts), new ReportAdapter(new ReportRepository()),
                new ViewAdapter(), getHostServices()::showDocument);
        stage.setTitle("SIT Campus Lost & Found");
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
