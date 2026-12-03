package service;

import dao.ActivityLogDAO;
import dao.BankAccountDAO;
import dao.TransactionDAO;
import exception.DataAccessException;
import exception.InvalidOperationException;
import exception.ValidationException;
import model.ActivityLog;
import model.BankAccount;
import model.Transaction;
import model.User;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import static service.ServiceUtil.createNoteOrWarn;
import static service.ServiceUtil.requireRange;
import static service.ServiceUtil.requireText;
import static service.ServiceUtil.withTag;

/**
 * Service for handling deposits, withdrawals, transfers, and wires
 */
public class TransactionService {

    private static final String WIRE_TAG = "wire-transfer";

    private final BankAccountDAO bankAccountDAO;
    private final TransactionDAO transactionDAO;
    private final AuthService authService;
    private final AccountService accountService;
    private final NoteService noteService;
    private final ActivityRecorder activity;
    private final TransactionManager tx;

    public TransactionService(BankAccountDAO baDAO, TransactionDAO tDAO, ActivityLogDAO alDAO, AuthService authService,
                              AccountService accountService, NoteService noteService, TransactionManager tx) {
        this.bankAccountDAO = baDAO;
        this.transactionDAO = tDAO;
        this.authService = authService;
        this.accountService = accountService;
        this.noteService = noteService;
        this.activity = new ActivityRecorder(alDAO);
        this.tx = tx;
    }

    public Transaction deposit(User customer, long accountId, BigDecimal amount) {
        User verified = authService.requireCustomer(customer);
        BigDecimal value = requireAmount(amount);

        BankAccount account = accountService.getActiveAccount(verified, accountId);
        return tx.inTransaction(() -> post(account, Transaction.Type.DEPOSIT, value, null));
    }

    public Transaction withdraw(User customer, long accountId, BigDecimal amount) {
        User verified = authService.requireCustomer(customer);
        BigDecimal value = requireAmount(amount);

        BankAccount account = accountService.getActiveAccount(verified, accountId);
        return tx.inTransaction(() -> post(account, Transaction.Type.WITHDRAW, value, null));
    }

    public List<Transaction> transfer(User customer, long fromAccountId, long toAccountId, BigDecimal amount) {
        User verified = authService.requireCustomer(customer);
        BigDecimal value = requireAmount(amount);
        requireDistinct(fromAccountId, toAccountId);

        BankAccount from = accountService.getActiveAccount(verified, fromAccountId);
        BankAccount to = accountService.getTransferTarget(verified, toAccountId);
        return moveFunds(from, to, value, null);
    }

    /** A note is required for wire transfers; once money moves, log and note failures should be warnings. */
    public Result<List<Transaction>> wireTransfer(User employee, long fromAccountId, long toAccountId,
                                                  BigDecimal amount, String note, List<String> tags) {
        User verified = authService.requireEmployee(employee);
        String text = requireText(note, "A note explaining the wire transfer is required");
        List<String> noteTags = wireTags(tags);
        BigDecimal value = requireAmount(amount);
        requireDistinct(fromAccountId, toAccountId);

        BankAccount from = accountService.getActiveAccount(verified, fromAccountId);
        BankAccount to = accountService.getTransferTarget(verified, toAccountId);
        List<Transaction> transactions = moveFunds(from, to, value, verified.id());

        List<String> warnings = new ArrayList<>(activity.record(verified, ActivityLog.ActionType.WIRE_TRANSFER,
                from.getId(), from.getUser().id(),
                "Wired " + value + " from account " + fromAccountId + " to account " + toAccountId));
        // TODO: pass the withdrawal leg's transaction id once TransactionDAO.create returns it
        warnings.addAll(createNoteOrWarn(noteService, verified, from.getId(), text, noteTags,
                "The wire transfer completed, but the note could not be saved; please re-enter it."));
        return new Result<>(transactions, List.copyOf(warnings));
    }

    public Result<List<Transaction>> getHistory(User user, long accountId) {
        return history(user, accountId, t -> true);
    }

    public Result<List<Transaction>> getHistory(User user, long accountId, Instant start, Instant end) {
        requireRange(start, end);
        return history(user, accountId, t -> !t.date().isBefore(start) && t.date().isBefore(end));
    }

    public Result<List<Transaction>> getHistory(User user, long accountId, Transaction.Type type) {
        if (type == null)
            throw new ValidationException("Transaction type is required");
        return history(user, accountId, t -> t.type() == type);
    }


    // helpers //

    // getAccount checks access and logs employee views
    private Result<List<Transaction>> history(User user, long accountId, Predicate<Transaction> filter) {
        Result<BankAccount> viewed = accountService.getAccount(user, accountId);
        List<Transaction> transactions = transactionDAO.findByAccountId(accountId).stream().filter(filter).toList();
        return new Result<>(transactions, viewed.warnings());
    }

    private static BigDecimal requireAmount(BigDecimal amount) {
        if (amount == null)
            throw new ValidationException("An amount is required");
        if (amount.signum() <= 0)
            throw new ValidationException("Amount must be greater than zero");
        if (amount.stripTrailingZeros().scale() > 2)
            throw new ValidationException("Amount cannot have more than two decimal places");

        return amount.setScale(2, RoundingMode.UNNECESSARY);
    }

    private static void requireDistinct(long fromAccountId, long toAccountId) {
        if (fromAccountId == toAccountId)
            throw new ValidationException("Cannot transfer money to the same account");
    }

    private static void requireSufficientFunds(BankAccount account, BigDecimal amount) {
        if (account.getBalance().compareTo(amount) < 0)
            throw new InvalidOperationException("Insufficient funds in account " + account.getId());
    }

    // validated before money moves, so a bad tag can't leave a wire without its note
    private static List<String> wireTags(List<String> tags) {
        return NoteService.normalizeTags(withTag(WIRE_TAG, tags));
    }

    private Transaction post(BankAccount account, Transaction.Type type, BigDecimal amount, Long employeeId) {
        if (type == Transaction.Type.WITHDRAW)
            requireSufficientFunds(account, amount);

        BigDecimal newBalance = type == Transaction.Type.DEPOSIT
                ? account.getBalance().add(amount)
                : account.getBalance().subtract(amount);
        account.setBalance(newBalance);
        bankAccountDAO.update(account);

        // TODO: persist employeeId and return the saved transaction with its generated id once Transaction/TransactionDAO support them
        Transaction transaction = new Transaction(account.getId(), amount, Instant.now(), type, newBalance);
        if (!transactionDAO.create(transaction))
            throw new DataAccessException("The transaction could not be recorded, please try again.");
        return transaction;
    }

    private List<Transaction> moveFunds(BankAccount from, BankAccount to, BigDecimal amount, Long employeeId) {
        return tx.inTransaction(() -> List.of(
                post(from, Transaction.Type.WITHDRAW, amount, employeeId),
                post(to, Transaction.Type.DEPOSIT, amount, employeeId)
        ));
    }}
