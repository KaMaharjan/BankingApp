package service;

import dao.ActivityLogDAO;
import dao.BankAccountDAO;
import dao.UserDAO;
import exception.AuthException;
import exception.DataAccessException;
import exception.InvalidOperationException;
import exception.NotFoundException;
import exception.ValidationException;
import model.ActivityLog;
import model.BankAccount;
import model.User;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;

/**
 * Service for account ownership and status checks
 */
public class AccountService {

    private final BankAccountDAO bankAccountDAO;
    private final UserDAO userDAO;
    private final ActivityLogDAO activityLogDAO;
    private final AuthService authService;

    public AccountService(BankAccountDAO baDAO, UserDAO userDAO, ActivityLogDAO alDAO, AuthService authService) {
        this.bankAccountDAO = baDAO;
        this.userDAO = userDAO;
        this.activityLogDAO = alDAO;
        this.authService = authService;
    }

    public BankAccount openAccount(User customer, BankAccount.Type type) {
        authService.requireCustomer(customer);
        if (type == null)
            throw new ValidationException("Account type is required");

        BankAccount account = new BankAccount(customer, 0, type.name(), BigDecimal.ZERO, BankAccount.Status.ACTIVE);
        if (!bankAccountDAO.create(account))
            throw new DataAccessException("Account could not be opened, please try again.");

        // DAO doesn't return the id yet-- the newest account for this customer is the one just created
        return bankAccountDAO.findByUserId(customer.id()).stream()
                .max(Comparator.comparingLong(BankAccount::getId))
                .orElseThrow(() -> new DataAccessException("Account could not be opened, please try again."));
    }

    public List<BankAccount> getAccounts(User customer) {
        authService.requireCustomer(customer);
        return bankAccountDAO.findByUserId(customer.id());
    }

    public BankAccount getAccount(User user, long accountId) {
        requireRole(user);
        BankAccount account = findAccount(accountId);
        if (user.type() == User.Type.CUSTOMER && account.getUser().id() != user.id())
            throw new AuthException("You do not have access to this account");
        return account;
    }

    public User findCustomer(User employee, String username) {
        authService.requireEmployee(employee);
        if (username == null || username.isBlank())
            throw new ValidationException("Username is required");

        return userDAO.findByUsername(username.trim())
                .filter(u -> u.type() == User.Type.CUSTOMER)
                .orElseThrow(() -> new NotFoundException("Customer '" + username + "' not found"));
    }

    public Result<List<BankAccount>> getAccountsForCustomer(User employee, long customerId) {
        authService.requireEmployee(employee);
        User customer = userDAO.findById(customerId)
                .filter(u -> u.type() == User.Type.CUSTOMER)
                .orElseThrow(() -> new NotFoundException("Customer " + customerId + " not found"));

        List<BankAccount> accounts = bankAccountDAO.findByUserId(customer.id());
        List<String> warnings = log(employee, ActivityLog.ActionType.ACCOUNT_VIEW, null, customer.id(),
                "Viewed accounts for customer " + customer.credentials().username());
        return new Result<>(accounts, warnings);
    }

    public List<BankAccount> getAllAccounts(User employee) {
        authService.requireEmployee(employee);
        return bankAccountDAO.findAll();
    }

    public Result<BankAccount> freezeAccount(User employee, long accountId) {
        return changeStatus(employee, accountId, BankAccount.Status.ACTIVE, BankAccount.Status.FROZEN,
                ActivityLog.ActionType.ACCOUNT_FREEZE);
    }

    public Result<BankAccount> unfreezeAccount(User employee, long accountId) {
        return changeStatus(employee, accountId, BankAccount.Status.FROZEN, BankAccount.Status.ACTIVE,
                ActivityLog.ActionType.ACCOUNT_UNFREEZE);
    }

    public BankAccount closeAccount(User user, long accountId) {
        BankAccount account = getAccount(user, accountId);
        if (account.status == BankAccount.Status.CLOSED)
            throw new InvalidOperationException("Account is already closed");
        if (account.status == BankAccount.Status.FROZEN && user.type() == User.Type.CUSTOMER)
            throw new InvalidOperationException("Frozen accounts cannot be closed, please contact the bank");
        if (account.getBalance().signum() != 0)
            throw new InvalidOperationException("Account balance must be zero before closing");

        account.status = BankAccount.Status.CLOSED;
        bankAccountDAO.update(account);
        return account;
    }


    // helpers //

    private void requireRole(User user) {
        if (user == null)
            throw new AuthException("You must be logged in");
        if (user.type() == User.Type.EMPLOYEE)
            authService.requireEmployee(user);
        else
            authService.requireCustomer(user);
    }

    private BankAccount findAccount(long accountId) {
        return bankAccountDAO.findById(accountId)
                .orElseThrow(() -> new NotFoundException("Account " + accountId + " not found"));
    }

    private Result<BankAccount> changeStatus(User employee, long accountId, BankAccount.Status from,
                                             BankAccount.Status to, ActivityLog.ActionType action) {
        authService.requireEmployee(employee);
        BankAccount account = findAccount(accountId);
        if (account.status != from)
            throw new InvalidOperationException("Account " + accountId + " is " + account.status.name().toLowerCase()
                    + ", expected " + from.name().toLowerCase());

        account.status = to;
        bankAccountDAO.update(account);

        List<String> warnings = log(employee, action, account.getId(), account.getUser().id(),
                "Account " + accountId + " set to " + to);
        return new Result<>(account, warnings);
    }

    private List<String> log(User employee, ActivityLog.ActionType action, Long accountId, Long customerId,
                             String details) {
        try {
            ActivityLog entry = new ActivityLog(null, employee.id(), action, accountId, customerId, Instant.now(), details);
            if (activityLogDAO.create(entry))
                return List.of();
        } catch (RuntimeException ignored) {
        }
        return List.of("Action succeeded, but the activity log could not be recorded.");
    }
}
