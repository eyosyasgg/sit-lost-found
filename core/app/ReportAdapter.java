package core.app;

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
    public void insert(Item item) throws SQLException {
        repository.insert(item);
    }

    @Override
    public Item resolve(String id, User actor) throws SQLException {
        return repository.resolve(id, actor);
    }
}
