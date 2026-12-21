package core.app;

import core.accounts.AccountService;
import core.model.User;

import java.sql.SQLException;
import java.util.Optional;

final class AccountAdapter implements AppPorts.Accounts {
    private final AccountService service;

    AccountAdapter(AccountService service) {
        this.service = service;
    }

    @Override
    public Optional<User> signIn(String email, char[] password) throws SQLException {
        return service.signIn(email, password);
    }

    @Override
    public void registerStudent(String fullName, String email, char[] password,
                                String phone, String telegram, String studentId,
                                String dormBlock, int dormNumber) throws SQLException {
        service.registerStudent(fullName, email, password, phone, telegram, studentId,
                dormBlock, dormNumber);
    }
}
