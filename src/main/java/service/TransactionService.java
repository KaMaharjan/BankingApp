package service;

import config.postgres.TransactionRunner;
import dao.ActivityLogDAO;
import dao.BankAccountDAO;
import dao.TransactionDAO;
import model.Transaction;
import model.User;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Service for handling deposits, withdrawals, transfers, and wires
 */
public class TransactionService {

    private final BankAccountDAO bankAccountDAO;
    private final TransactionDAO transactionDAO;
    private final ActivityLogDAO activityLogDAO;
    private final AuthService authService;
    private final AccountService accountService;
    private final NoteService noteService;
    private final TransactionRunner tx;

    public TransactionService(BankAccountDAO baDAO, TransactionDAO tDAO, ActivityLogDAO alDAO, AuthService authService,
                              AccountService accountService, NoteService noteService, TransactionRunner tx) {
        this.bankAccountDAO = baDAO;
        this.transactionDAO = tDAO;
        this.activityLogDAO = alDAO;
        this.authService = authService;
        this.accountService = accountService;
        this.noteService = noteService;
        this.tx = tx;
    }

    public Transaction deposit(User customer, long accountId, BigDecimal amount) {
        throw new UnsupportedOperationException();
    }

    public Transaction withdraw(User customer, long accountId, BigDecimal amount) {
        throw new UnsupportedOperationException();
    }

    public List<Transaction> transfer(User customer, long fromAccountId, long toAccountId, BigDecimal amount) {
        throw new UnsupportedOperationException();
    }

    public List<Transaction> wireTransfer(User employee, long fromAccountId, long toAccountId, BigDecimal amount) {
        throw new UnsupportedOperationException();
    }

    public List<Transaction> getHistory(User user, long accountId) {
        throw new UnsupportedOperationException();
    }

    public List<Transaction> getHistory(User user, long accountId, Instant start, Instant end) {
        throw new UnsupportedOperationException();
    }

    public List<Transaction> getHistory(User user, long accountId, Transaction.Type type) {
        throw new UnsupportedOperationException();
    }
}
