package core.model;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

public final class Database {
    private Database() {
    }

    public static Path configPath() {
        return Path.of(System.getProperty("sit.config", ".env"));
    }

    /** Opens a PostgreSQL connection. The caller owns and closes it. */
    public static Connection connect() throws SQLException {
        Properties fileSettings = new Properties();
        try (var reader = Files.newBufferedReader(configPath())) {
            fileSettings.load(reader);
        } catch (NoSuchFileException ignored) {
            // Environment variables can supply all settings.
        } catch (IOException e) {
            throw new SQLException("Could not read .env in the working directory.", e);
        } catch (IllegalArgumentException e) {
            throw new SQLException("Could not parse .env as a Java properties file.", e);
        }

        String url = setting(fileSettings, "DB_URL").trim();
        if (!url.startsWith("jdbc:postgresql://")) {
            throw new SQLException("DB_URL must start with jdbc:postgresql://.");
        }

        Properties options = new Properties();
        options.setProperty("user", setting(fileSettings, "DB_USER").trim());
        options.setProperty("password", setting(fileSettings, "DB_PASSWORD"));
        options.setProperty("sslmode", "require");
        options.setProperty("connectTimeout", "5");
        options.setProperty("loginTimeout", "10");

        try {
            DriverManager.getDriver(url);
        } catch (SQLException e) {
            throw new SQLException("Check the PostgreSQL JDBC URL and add the driver JAR to the classpath.",
                    e.getSQLState(), e);
        }

        try {
            return DriverManager.getConnection(url, options);
        } catch (SQLException e) {
            String state = e.getSQLState();
            String message = state != null && state.startsWith("28")
                    ? "PostgreSQL rejected the login. Check DB_USER and DB_PASSWORD."
                    : "Could not connect to PostgreSQL. Check the host, port, network access, and SSL settings.";
            throw new SQLException(message, state, e);
        }
    }

    private static String setting(Properties fileSettings, String key) throws SQLException {
        String value = System.getenv().getOrDefault(key, fileSettings.getProperty(key));
        if (value == null || value.isBlank()) {
            throw new SQLException("Set " + key + " in .env or the environment.");
        }
        return value;
    }

    /** Runs a read-only check without loading the rest of the application. */
    public static void main(String[] args) {
        try (var connection = connect();
             var statement = connection.createStatement()) {
            statement.setQueryTimeout(5);
            try (var result = statement.executeQuery("SELECT 1")) {
                if (result.next() && result.getInt(1) == 1) {
                    System.out.println("PostgreSQL connection OK.");
                    return;
                }
            }
            System.err.println("PostgreSQL returned an unexpected result for SELECT 1.");
        } catch (SQLException e) {
            String state = e.getSQLState();
            System.err.println(e.getCause() instanceof SQLException || state == null
                    ? e.getMessage()
                    : "PostgreSQL connection check failed (SQLSTATE " + state + ").");
        }
        System.exit(1);
    }
}
