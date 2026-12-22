package core.app;

import java.nio.file.Path;

/** Packaged apps use a per-user config independent of the launcher's working directory. */
public final class Launcher {
    public static void main(String[] args) {
        System.setProperty("sit.config", Path.of(System.getProperty("user.home"), "SITLostFound", ".env").toString());
        SitApp.main(args);
    }
}
