package core.app;

import java.nio.file.Path;
import java.io.IOException;
import core.reports.PhotoStorage;
import core.model.Item;
import core.model.User;
import core.reports.ReportRepository;

import java.sql.SQLException;
import java.util.List;

final class ReportAdapter implements AppPorts.Reports {
    private final ReportRepository repository;

    ReportAdapter(ReportRepository repository) {
        this.repository = repository;
    }

    @Override
    public List<Item> findAll() throws SQLException {
        return repository.findAll();
    }

    @Override
    public void insert(Item item, Path file) throws SQLException {
        if (file == null) {
            repository.insert(item);
            return;
        }

        PhotoStorage storage;
        String ref;
        try {
            storage = PhotoStorage.configured();
            ref = storage.upload(file);
        } catch (IOException | SQLException e) {
            throw new PhotoFailure(e);
        }
        item.setImageUrl(ref);
        try {
            repository.insert(item);
        } catch (SQLException | RuntimeException failure) {
            // Storage refuses cleanup once a report references the photo.
            try {
                storage.discardPending(ref);
            } catch (IOException cleanup) {
                failure.addSuppressed(cleanup);
            }
            item.setImageUrl(null);
            throw failure;
        }
    }

    static final class PhotoFailure extends SQLException {
        PhotoFailure(Exception cause) {
            super("Photo upload failed.", cause);
        }
    }

    @Override
    public Item resolve(String id, User actor) throws SQLException {
        return repository.resolve(id, actor);
    }
}
