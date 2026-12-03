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
import java.util.ArrayList;
import java.util.List;

/**
 * Service for account ownership and status functionality
 */
public class AccountService {

    private static final String FROZEN_TAG = "account-frozen";
    private static final String UNFROZEN_TAG = "account-unfrozen";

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
        User verified = authService.requireCustomer(customer);

        if (type == null)
            throw new ValidationException("Account type is required");

        BankAccount account = new BankAccount(verified, 0, type.name(), BigDecimal.ZERO, BankAccount.Status.ACTIVE);
        if ((account = bankAccountDAO.create(account)) == null)
            throw new DataAccessException("Account could not be opened, please try again.");

        return bankAccountDAO.findById(account.getId())
                .orElseThrow(() -> new DataAccessException("Account could not be opened, please try again."));
    }

    public List<BankAccount> getAccounts(User customer) {
        User verified = authService.requireCustomer(customer);

        return bankAccountDAO.findByUserId(verified.id());
    }

    public Result<BankAccount> getAccount(User user, long accountId) {
        User verified = authService.requireUser(user);
        BankAccount account = requireAccess(verified, accountId);

        List<String> warnings;
        if (verified.type() == User.Type.EMPLOYEE)
            warnings = log(verified, ActivityLog.ActionType.ACCOUNT_VIEW, account.getId(), account.getUser().id(),
                    "Viewed account " + accountId);
        else warnings = List.of();
        return new Result<>(account, warnings);
    }

    public BankAccount getActiveAccount(User user, long accountId) {
        User verified = authService.requireUser(user);

        BankAccount account = requireAccess(verified, accountId);
        switch (account.status) {
            case FROZEN -> throw new InvalidOperationException(verified.type() == User.Type.CUSTOMER
                    ? "This account is frozen, please contact the bank"
                    : "Account " + accountId + " is frozen");
            case CLOSED -> throw new InvalidOperationException("Account " + accountId + " is closed");
            default -> { return account; }
        }
    }

    /**
     * Only for TransactionService - sender may not own the transfer destination.
     * Package-private so the presentation layer can't use it to read other customers' accounts.
     */
    BankAccount getTransferTarget(User user, long accountId) {
        authService.requireUser(user);

        BankAccount account = findAccount(accountId);
        if (account.status != BankAccount.Status.ACTIVE)
            throw new InvalidOperationException("Account " + accountId + " cannot receive transfers");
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
        User verified = authService.requireEmployee(employee);

        User customer = userDAO.findById(customerId)
                .filter(u -> u.type() == User.Type.CUSTOMER)
                .orElseThrow(() -> new NotFoundException("Customer " + customerId + " not found"));

        return new Result<>(
                bankAccountDAO.findByUserId(customer.id()),
                log(verified, ActivityLog.ActionType.ACCOUNT_VIEW, null, customer.id(),
                "Viewed accounts for customer " + customer.credentials().username())
        );
    }

    public Result<List<BankAccount>> getAllAccounts(User employee) {
        User verified = authService.requireEmployee(employee);

        return new Result<>(
                bankAccountDAO.findAll(),
                log(verified, ActivityLog.ActionType.ACCOUNT_VIEW, null, null,
                "Viewed all accounts")
        );
    }


    public Result<BankAccount> freezeAccount(User employee, long accountId, String note, List<String> tags) {
        if (note == null || note.isBlank())
            throw new ValidationException("A note is required to freeze an account, explaining the reason for freezing");

        return changeStatus(employee, accountId, BankAccount.Status.ACTIVE, BankAccount.Status.FROZEN,
                ActivityLog.ActionType.ACCOUNT_FREEZE, note, tags, FROZEN_TAG);
    }

    public Result<BankAccount> unfreezeAccount(User employee, long accountId, String note, List<String> tags) {
        if (note == null || note.isBlank())
            throw new ValidationException("A note explaining the outcome is required to unfreeze an account");

        return changeStatus(employee, accountId, BankAccount.Status.FROZEN, BankAccount.Status.ACTIVE,
                ActivityLog.ActionType.ACCOUNT_UNFREEZE, note, tags, UNFROZEN_TAG);
    }

    public BankAccount closeAccount(User user, long accountId) {
        User verified = authService.requireUser(user);

        BankAccount account = requireAccess(verified, accountId);
        if (account.status == BankAccount.Status.CLOSED)
            throw new InvalidOperationException("Account is already closed");
        if (account.status == BankAccount.Status.FROZEN && verified.type() == User.Type.CUSTOMER)
            throw new InvalidOperationException("Frozen accounts cannot be closed, please contact the bank");
        if (account.getBalance().signum() != 0)
            throw new InvalidOperationException("Account balance must be zero before closing");

        // else
        account.status = BankAccount.Status.CLOSED;
        bankAccountDAO.update(account);
        return account;
    }


    // helpers //

    private BankAccount requireAccess(User verified, long accountId) {
        BankAccount account = findAccount(accountId);
        boolean isEmployee = verified.type() == User.Type.EMPLOYEE;
        boolean isOwner = verified.type() == User.Type.CUSTOMER && account.getUser().id() == verified.id();
        if (!isEmployee && !isOwner)
            throw new AuthException("You do not have access to this account");
        return account;
    }

    private BankAccount findAccount(long accountId) {
        return bankAccountDAO.findById(accountId)
                .orElseThrow(() -> new NotFoundException("Account " + accountId + " not found"));
    }

    private Result<BankAccount> changeStatus(User employee, long accountId, BankAccount.Status from,
                                             BankAccount.Status to, ActivityLog.ActionType action,
                                             String note, List<String> tags, String statusTag) {
        User verified = authService.requireEmployee(employee);

        BankAccount account = findAccount(accountId);
        if (account.status != from)
            throw new InvalidOperationException(
                    "Account " + accountId + " is " + account.status.name().toLowerCase()
                            + ", expected " + from.name().toLowerCase()
            );

        // else
        account.status = to;
        bankAccountDAO.update(account);

        // PostgreSQL is the system of record: Mongo failures past this point become warnings
        List<String> warnings = new ArrayList<>(log(verified, action, account.getId(), account.getUser().id(),
                "Account " + accountId + " set to " + to));
        if (note != null && !note.isBlank())
            warnings.addAll(addNote(verified, accountId, note, tags, statusTag));
        return new Result<>(account, List.copyOf(warnings));
    }

    private List<String> addNote(User employee, long accountId, String note, List<String> tags, String statusTag) {
        List<String> allTags = new ArrayList<>();
        allTags.add(statusTag);
        if (tags != null)
            allTags.addAll(tags);

        try {
            noteService.createNote(employee, accountId, note, null, allTags);
            return List.of();
        } catch (RuntimeException e) {
            return List.of("Account status was changed, but the note could not be saved; please re-enter it.");
        }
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
