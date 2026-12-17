package tests;

import core.app.AppShell;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;

public final class FixtureApp extends Application {
    private AppShell shell;

    @Override
    public void start(Stage stage) {
        FixtureBackend backend = new FixtureBackend();
        shell = new AppShell(backend, backend, new FixtureViews(), getHostServices()::showDocument);
        stage.setTitle("SIT Campus Lost & Found — Fixture");
        stage.setScene(new Scene(shell.node(), 720, 520));
        stage.show();
    }

    @Override
    public void stop() {
        shell.close();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
