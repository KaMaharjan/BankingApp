package service;

import dao.ActivityLogDAO;
import dao.BankAccountDAO;
import dao.UserDAO;
import model.BankAccount;
import model.User;

import java.util.List;

/**
 * Service for account ownership and status checks
 */
public class AccountService {

    private final BankAccountDAO bankAccountDAO;
    private final UserDAO userDAO;
    private final ActivityLogDAO activityLogDAO;
    private final AuthService authService;
    private final NoteService noteService;

    public AccountService(BankAccountDAO baDAO, UserDAO userDAO, ActivityLogDAO alDAO,
                          AuthService authService, NoteService noteService) {
        this.bankAccountDAO = baDAO;
        this.userDAO = userDAO;
        this.activityLogDAO = alDAO;
        this.authService = authService;
        this.noteService = noteService;
    }

    public BankAccount openAccount(User customer, BankAccount.Type type) {
        authService.requireCustomer(customer);

        return null;
    }

    public List<BankAccount> getAccounts(User customer) {
        throw new UnsupportedOperationException();
    }

    public BankAccount getAccount(User user, long accountId) {
        throw new UnsupportedOperationException();
    }

    public User findCustomer(User employee, String username) {
        throw new UnsupportedOperationException();
    }

    public List<BankAccount> getAccountsForCustomer(User employee, long customerId) {
        throw new UnsupportedOperationException();
    }

    public List<BankAccount> getAllAccounts(User employee) {
        throw new UnsupportedOperationException();
    }

    public BankAccount freezeAccount(User employee, long accountId) {
        throw new UnsupportedOperationException();
    }

    public BankAccount unfreezeAccount(User employee, long accountId) {
        throw new UnsupportedOperationException();
    }

    public BankAccount closeAccount(User user, long accountId) {
        throw new UnsupportedOperationException();
    }
}
