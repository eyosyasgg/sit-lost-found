package core.reports;

import core.model.Database;
import core.model.FoundItem;
import core.model.Item;
import core.model.LostItem;
import core.model.User;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Saves and loads lost and found reports in sit.reports.
 * The database only stores rows: who may resolve a report is decided by
 * {@link Item#canResolve(User)}.
 */
public class ReportRepository {

    /** Opens a new connection. The repository closes every connection it opens. */
    @FunctionalInterface
    public interface ConnectionSource {
        Connection open() throws SQLException;
    }

    private static final String COLUMNS =
            "id, reporter_id, reporter_name, reporter_contact_info, report_type, "
                    + "title, description, category_tag, location, image_url, "
                    + "last_seen_time, urgent, dropoff_location, verification_question, "
                    + "resolved, created_at";

    private static final String FIND_ALL_SQL =
            "SELECT " + COLUMNS + " FROM sit.reports ORDER BY created_at DESC, id ASC";

    // resolved is left to its database default (FALSE): sit_app cannot insert it.
    private static final String INSERT_SQL =
            "INSERT INTO sit.reports "
                    + "(id, reporter_id, reporter_name, reporter_contact_info, report_type, "
                    + "title, description, category_tag, location, image_url, "
                    + "last_seen_time, urgent, dropoff_location, verification_question, created_at) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

    private static final String LOCK_SQL =
            "SELECT " + COLUMNS + " FROM sit.reports WHERE id = ? FOR UPDATE";

    private static final String RESOLVE_SQL =
            "UPDATE sit.reports SET resolved = TRUE WHERE id = ?";

    private final ConnectionSource connections;

    /** Uses the application database from .env or the environment. */
    public ReportRepository() {
        this(Database::connect);
    }

    public ReportRepository(ConnectionSource connections) {
        this.connections = Objects.requireNonNull(connections, "Connection source is required.");
    }

    /** Every report, newest first. Ties are ordered by id. */
    public List<Item> findAll() throws SQLException {
        try (Connection connection = connections.open();
             PreparedStatement statement = connection.prepareStatement(FIND_ALL_SQL);
             ResultSet row = statement.executeQuery()) {
            List<Item> items = new ArrayList<>();
            while (row.next()) {
                items.add(mapRow(row));
            }
            return items;
        }
    }

    /** Saves a new, open report. Fields of the other subtype are stored as SQL NULL. */
    public void insert(Item item) throws SQLException {
        if (item == null) {
            throw new IllegalArgumentException("Report is required.");
        }
        if (item.isResolved()) {
            throw new IllegalArgumentException("A new report cannot already be resolved.");
        }

        try (Connection connection = connections.open();
             PreparedStatement statement = connection.prepareStatement(INSERT_SQL)) {
            statement.setString(1, item.getId());
            statement.setString(2, item.getReporterId());
            statement.setString(3, item.getReporterName());
            statement.setString(4, item.getReporterContactInfo());
            statement.setString(6, item.getTitle());
            statement.setString(7, item.getDescription());
            statement.setString(8, item.getCategoryTag());
            statement.setString(9, item.getLocation());
            setNullableText(statement, 10, item.getImageUrl());

            if (item instanceof LostItem lost) {
                statement.setString(5, "LOST");
                statement.setString(11, lost.getLastSeenTime());
                statement.setBoolean(12, lost.isUrgent());
                statement.setNull(13, Types.VARCHAR);
                statement.setNull(14, Types.VARCHAR);
            } else if (item instanceof FoundItem found) {
                statement.setString(5, "FOUND");
                statement.setNull(11, Types.VARCHAR);
                statement.setNull(12, Types.BOOLEAN);
                statement.setString(13, found.getDropoffLocation());
                setNullableText(statement, 14, found.getVerificationQuestion());
            } else {
                throw new IllegalArgumentException("Unsupported report type.");
            }

            // PostgreSQL keeps microseconds, so store exactly what will load back.
            statement.setObject(15, item.getCreatedAt().truncatedTo(ChronoUnit.MICROS));

            if (statement.executeUpdate() != 1) {
                throw new SQLException("The report was not saved.");
            }
        }
    }

    /**
     * Marks a report as resolved and returns it as now stored.
     * The row is locked, and permission is checked against that current row.
     * Resolving an already-resolved report again is allowed and changes nothing.
     *
     * @throws SecurityException if the actor may not resolve this report
     * @throws SQLException if the report is missing, invalid, or the database fails
     */
    public Item resolve(String id, User actor) throws SQLException {
        if (id == null || id.isBlank()) {
            throw new SQLException("Report id is required.");
        }

        try (Connection connection = connections.open()) {
            connection.setAutoCommit(false);
            try {
                Item current;
                try (PreparedStatement lock = connection.prepareStatement(LOCK_SQL)) {
                    lock.setString(1, id.trim());
                    try (ResultSet row = lock.executeQuery()) {
                        if (!row.next()) {
                            throw new SQLException("Report not found.", "02000");
                        }
                        current = mapRow(row);
                    }
                }

                boolean alreadyResolved = current.isResolved();
                current.markAsResolved(actor);

                if (!alreadyResolved) {
                    try (PreparedStatement update = connection.prepareStatement(RESOLVE_SQL)) {
                        update.setString(1, current.getId());
                        if (update.executeUpdate() != 1) {
                            throw new SQLException("The report was not resolved.");
                        }
                    }
                }
                connection.commit();
                return current;
            } catch (SQLException | RuntimeException e) {
                rollback(connection, e);
                throw e;
            }
        }
    }

    private static Item mapRow(ResultSet row) throws SQLException {
        String id = row.getString("id");
        try {
            String type = row.getString("report_type");
            String normalizedType = type == null ? "" : type.trim().toUpperCase(Locale.ROOT);

            LocalDateTime createdAt = row.getObject("created_at", LocalDateTime.class);
            if (createdAt == null) {
                throw new IllegalArgumentException("created_at is missing");
            }
            boolean resolved = row.getBoolean("resolved");
            if (row.wasNull()) {
                throw new IllegalArgumentException("resolved is missing");
            }
            // The reporter snapshot is what the feed shows, so it must be complete.
            requireStored(row.getString("reporter_name"), "reporter_name");
            requireStored(row.getString("reporter_contact_info"), "reporter_contact_info");

            switch (normalizedType) {
                case "LOST": {
                    boolean urgent = row.getBoolean("urgent");
                    if (row.wasNull()) {
                        throw new IllegalArgumentException("urgent is missing");
                    }
                    requireStored(row.getString("last_seen_time"), "last_seen_time");
                    requireAbsent(row.getString("dropoff_location"), "dropoff_location");
                    requireAbsent(row.getString("verification_question"), "verification_question");
                    return new LostItem(
                            id,
                            row.getString("reporter_id"),
                            row.getString("reporter_name"),
                            row.getString("reporter_contact_info"),
                            row.getString("title"),
                            row.getString("description"),
                            row.getString("category_tag"),
                            row.getString("location"),
                            row.getString("image_url"),
                            resolved,
                            createdAt,
                            row.getString("last_seen_time"),
                            urgent);
                }
                case "FOUND":
                    requireStored(row.getString("dropoff_location"), "dropoff_location");
                    requireAbsent(row.getString("last_seen_time"), "last_seen_time");
                    row.getBoolean("urgent");
                    if (!row.wasNull()) {
                        throw new IllegalArgumentException("urgent is set on a found report");
                    }
                    return new FoundItem(
                            id,
                            row.getString("reporter_id"),
                            row.getString("reporter_name"),
                            row.getString("reporter_contact_info"),
                            row.getString("title"),
                            row.getString("description"),
                            row.getString("category_tag"),
                            row.getString("location"),
                            row.getString("image_url"),
                            resolved,
                            createdAt,
                            row.getString("dropoff_location"),
                            row.getString("verification_question"));
                default:
                    throw new IllegalArgumentException("unknown report type");
            }
        } catch (IllegalArgumentException e) {
            throw new SQLException("Stored report " + id + " is invalid.", e);
        }
    }

    // insert always writes these, so an empty value means the row was damaged.
    private static void requireStored(String value, String column) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(column + " is missing");
        }
    }

    // insert stores the other subtype's fields as SQL NULL.
    private static void requireAbsent(String value, String column) {
        if (value != null) {
            throw new IllegalArgumentException(column + " is set on the wrong report type");
        }
    }

    private static void setNullableText(PreparedStatement statement, int index, String value)
            throws SQLException {
        if (value == null || value.isBlank()) {
            statement.setNull(index, Types.VARCHAR);
        } else {
            statement.setString(index, value.trim());
        }
    }

    private static void rollback(Connection connection, Exception cause) {
        try {
            connection.rollback();
        } catch (SQLException rollbackFailure) {
            cause.addSuppressed(rollbackFailure);
        }
    }
}
