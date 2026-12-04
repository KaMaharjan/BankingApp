package service;

import dao.ActivityLogDAO;
import dao.BankAccountDAO;
import dao.TransactionDAO;
import dao.UserDAO;
import exception.AuthException;
import exception.DataAccessException;
import exception.InvalidOperationException;
import exception.ValidationException;
import model.ActivityLog;
import model.BankAccount;
import model.Transaction;
import model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.stubbing.Answer;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TransactionServiceTest {

    private static final long FROM_ID = 100;
    private static final long TO_ID = 200;

    @Mock private BankAccountDAO accountDAO;
    @Mock private TransactionDAO transactionDAO;
    @Mock private ActivityLogDAO logDAO;
    @Mock private UserDAO userDAO;
    @Mock private AccountService accountService;
    @Mock private NoteService noteService;

    private FakeTransactionManager tx;
    private TransactionService service;
    private User alice;
    private User bob;
    private User employee;

    /** Runs the task directly and counts how many database transactions were opened. */
    private static final class FakeTransactionManager implements TransactionManager {
        int opened;

        @Override
        public <T> T inTransaction(Supplier<T> task) {
            opened++;
            return task.get();
        }
    }

    @BeforeEach
    void setUp() {
        alice = user(1, "alice", User.Type.CUSTOMER);
        bob = user(2, "bob", User.Type.CUSTOMER);
        employee = user(3, "emp", User.Type.EMPLOYEE);

        lenient().when(userDAO.findById(alice.id())).thenReturn(Optional.of(alice));
        lenient().when(userDAO.findById(bob.id())).thenReturn(Optional.of(bob));
        lenient().when(userDAO.findById(employee.id())).thenReturn(Optional.of(employee));

        tx = new FakeTransactionManager();
        service = new TransactionService(accountDAO, transactionDAO, logDAO, new AuthService(userDAO),
                accountService, noteService, tx);
    }

    private static User user(long id, String username, User.Type type) {
        return new User(id, new User.Name(username, "Test"), new User.Credentials(username, "hash"), type);
    }

    private static BankAccount account(long id, User owner, String balance) {
        return new BankAccount(owner, id, "checking", new BigDecimal(balance), BankAccount.Status.ACTIVE);
    }

    private BankAccount active(User caller, BankAccount account) {
        when(accountService.getActiveAccount(caller, account.getId())).thenReturn(account);
        return account;
    }

    private BankAccount target(User caller, BankAccount account) {
        when(accountService.getTransferTarget(caller, account.getId())).thenReturn(account);
        return account;
    }

    private long nextId = 500;

    // mimics the DAO returning the saved row with its generated id
    private Answer<Transaction> saveWithId() {
        return inv -> {
            Transaction t = inv.getArgument(0);
            return new Transaction(nextId++, t.accountId(), t.amount(), t.date(), t.type(), t.balance());
        };
    }

    private void recordsSucceed() {
        when(transactionDAO.create(any())).thenAnswer(saveWithId());
    }

    private List<Transaction> recorded(int times) {
        ArgumentCaptor<Transaction> captor = ArgumentCaptor.forClass(Transaction.class);
        verify(transactionDAO, times(times)).create(captor.capture());
        return captor.getAllValues();
    }

    private static Transaction at(Instant date, Transaction.Type type) {
        return new Transaction(1, FROM_ID, BigDecimal.TEN, date, type, BigDecimal.TEN);
    }

    @Nested
    class Deposit {
        @Test
        void increasesBalanceAndRecordsTransaction() {
            BankAccount acct = active(alice, account(FROM_ID, alice, "50.00"));
            recordsSucceed();

            Transaction result = service.deposit(alice, FROM_ID, new BigDecimal("25.50"));

            assertEquals(new BigDecimal("75.50"), acct.getBalance());
            verify(accountDAO).update(acct);
            assertEquals(0, recorded(1).get(0).id());
            assertEquals(500, result.id());
            assertEquals(Transaction.Type.DEPOSIT, result.type());
            assertEquals(new BigDecimal("25.50"), result.amount());
            assertEquals(new BigDecimal("75.50"), result.balance());
            assertEquals(FROM_ID, result.accountId());
            assertEquals(1, tx.opened);
        }

        @Test
        void wholeAmountIsScaledToCents() {
            active(alice, account(FROM_ID, alice, "0.00"));
            recordsSucceed();

            assertEquals(new BigDecimal("5.00"), service.deposit(alice, FROM_ID, new BigDecimal("5")).amount());
        }

        @Test
        void invalidAmountsAreRejectedBeforeAnyLookup() {
            for (String bad : List.of("0", "-1.00", "1.001")) {
                assertThrows(ValidationException.class, () -> service.deposit(alice, FROM_ID, new BigDecimal(bad)), bad);
            }
            assertThrows(ValidationException.class, () -> service.deposit(alice, FROM_ID, null));
            verifyNoInteractions(accountService, accountDAO, transactionDAO);
        }

        @Test
        void trailingZerosBeyondCentsAreAllowed() {
            active(alice, account(FROM_ID, alice, "0.00"));
            recordsSucceed();

            assertEquals(new BigDecimal("1.50"), service.deposit(alice, FROM_ID, new BigDecimal("1.5000")).amount());
        }

        @Test
        void employeeCannotDeposit() {
            assertThrows(AuthException.class, () -> service.deposit(employee, FROM_ID, BigDecimal.ONE));
            verifyNoInteractions(accountService, accountDAO, transactionDAO);
        }

        @Test
        void inaccessibleOrFrozenAccountWritesNothing() {
            when(accountService.getActiveAccount(alice, FROM_ID))
                    .thenThrow(new InvalidOperationException("This account is frozen, please contact the bank"));

            assertThrows(InvalidOperationException.class, () -> service.deposit(alice, FROM_ID, BigDecimal.ONE));
            verifyNoInteractions(accountDAO, transactionDAO);
        }

        @Test
        void failedTransactionRecordThrowsDataAccessException() {
            active(alice, account(FROM_ID, alice, "0.00"));
            when(transactionDAO.create(any())).thenReturn(null);

            assertThrows(DataAccessException.class, () -> service.deposit(alice, FROM_ID, BigDecimal.ONE));
        }
    }

    @Nested
    class Withdraw {
        @Test
        void decreasesBalanceAndRecordsTransaction() {
            BankAccount acct = active(alice, account(FROM_ID, alice, "50.00"));
            recordsSucceed();

            Transaction result = service.withdraw(alice, FROM_ID, new BigDecimal("20.00"));

            assertEquals(new BigDecimal("30.00"), acct.getBalance());
            assertEquals(Transaction.Type.WITHDRAW, result.type());
            assertEquals(new BigDecimal("30.00"), result.balance());
            verify(accountDAO).update(acct);
        }

        @Test
        void canWithdrawEntireBalance() {
            BankAccount acct = active(alice, account(FROM_ID, alice, "20.00"));
            recordsSucceed();

            service.withdraw(alice, FROM_ID, new BigDecimal("20.00"));

            assertEquals(0, acct.getBalance().signum());
        }

        @Test
        void overdraftIsRejectedAndNothingIsWritten() {
            BankAccount acct = active(alice, account(FROM_ID, alice, "20.00"));

            assertThrows(InvalidOperationException.class,
                    () -> service.withdraw(alice, FROM_ID, new BigDecimal("20.01")));
            assertEquals(new BigDecimal("20.00"), acct.getBalance());
            verifyNoInteractions(accountDAO, transactionDAO);
        }

        @Test
        void employeeCannotWithdraw() {
            assertThrows(AuthException.class, () -> service.withdraw(employee, FROM_ID, BigDecimal.ONE));
            verifyNoInteractions(accountService);
        }
    }

    @Nested
    class Transfer {
        @Test
        void movesFundsInOneTransaction() {
            BankAccount from = active(alice, account(FROM_ID, alice, "100.00"));
            BankAccount to = target(alice, account(TO_ID, bob, "10.00"));
            recordsSucceed();

            List<Transaction> legs = service.transfer(alice, FROM_ID, TO_ID, new BigDecimal("40.00"));

            assertEquals(new BigDecimal("60.00"), from.getBalance());
            assertEquals(new BigDecimal("50.00"), to.getBalance());
            assertEquals(2, legs.size());
            assertEquals(Transaction.Type.WITHDRAW, legs.get(0).type());
            assertEquals(FROM_ID, legs.get(0).accountId());
            assertEquals(Transaction.Type.DEPOSIT, legs.get(1).type());
            assertEquals(TO_ID, legs.get(1).accountId());
            assertEquals(500, legs.get(0).id());
            assertEquals(501, legs.get(1).id());
            assertEquals(2, recorded(2).size());
            assertEquals(1, tx.opened);
        }

        @Test
        void sameAccountIsRejected() {
            assertThrows(ValidationException.class, () -> service.transfer(alice, FROM_ID, FROM_ID, BigDecimal.ONE));
            verifyNoInteractions(accountService, accountDAO, transactionDAO);
        }

        @Test
        void insufficientFundsWritesNothing() {
            BankAccount from = active(alice, account(FROM_ID, alice, "5.00"));
            BankAccount to = target(alice, account(TO_ID, bob, "0.00"));

            assertThrows(InvalidOperationException.class,
                    () -> service.transfer(alice, FROM_ID, TO_ID, new BigDecimal("5.01")));
            assertEquals(new BigDecimal("5.00"), from.getBalance());
            assertEquals(new BigDecimal("0.00"), to.getBalance());
            verifyNoInteractions(accountDAO, transactionDAO);
        }

        @Test
        void failedDepositLegFailsTheWholeTransaction() {
            active(alice, account(FROM_ID, alice, "100.00"));
            target(alice, account(TO_ID, bob, "0.00"));
            when(transactionDAO.create(any())).thenAnswer(saveWithId()).thenReturn(null);

            // the exception escapes the single inTransaction call, so the real runner rolls back the withdrawal too
            assertThrows(DataAccessException.class,
                    () -> service.transfer(alice, FROM_ID, TO_ID, new BigDecimal("10.00")));
            assertEquals(1, tx.opened);
        }

        @Test
        void ineligibleTargetWritesNothing() {
            active(alice, account(FROM_ID, alice, "100.00"));
            when(accountService.getTransferTarget(alice, TO_ID))
                    .thenThrow(new InvalidOperationException("Account " + TO_ID + " cannot receive transfers"));

            assertThrows(InvalidOperationException.class, () -> service.transfer(alice, FROM_ID, TO_ID, BigDecimal.ONE));
            verifyNoInteractions(accountDAO, transactionDAO);
        }

        @Test
        void employeeCannotUseCustomerTransfer() {
            assertThrows(AuthException.class, () -> service.transfer(employee, FROM_ID, TO_ID, BigDecimal.ONE));
            verifyNoInteractions(accountService);
        }
    }

    @Nested
    class WireTransfer {
        private static final String NOTE = "Customer called and requested the wire";

        private void wireAccounts(String fromBalance) {
            active(employee, account(FROM_ID, alice, fromBalance));
            target(employee, account(TO_ID, bob, "0.00"));
        }

        private void notesSucceed() {
            when(noteService.createNote(any(), anyLong(), any(), any(), any())).thenReturn(new Result<>(null, List.of()));
        }

        @Test
        void movesFundsLogsAndSavesTaggedNote() {
            wireAccounts("100.00");
            recordsSucceed();
            when(logDAO.create(any())).thenReturn(true);
            notesSucceed();

            Result<List<Transaction>> result = service.wireTransfer(employee, FROM_ID, TO_ID, new BigDecimal("30.00"),
                    "  " + NOTE + "  ", List.of(" Customer Request ", "wire-transfer"));

            assertEquals(2, result.value().size());
            assertEquals(List.of(), result.warnings());
            assertEquals(1, tx.opened);

            ArgumentCaptor<ActivityLog> log = ArgumentCaptor.forClass(ActivityLog.class);
            verify(logDAO).create(log.capture());
            assertEquals(ActivityLog.ActionType.WIRE_TRANSFER, log.getValue().actionType());
            assertEquals(employee.id(), log.getValue().employeeId());
            assertEquals(FROM_ID, log.getValue().bankAccountId());
            assertEquals(alice.id(), log.getValue().customerId());
            assertTrue(log.getValue().details().contains("transactions 500, 501"));

            verify(noteService).createNote(eq(employee), eq(FROM_ID), eq(NOTE), eq(500L),
                    eq(List.of("wire-transfer", "customer-request")));
        }

        @Test
        void wireTagIsAddedWhenNoTagsGiven() {
            wireAccounts("100.00");
            recordsSucceed();
            when(logDAO.create(any())).thenReturn(true);
            notesSucceed();

            service.wireTransfer(employee, FROM_ID, TO_ID, BigDecimal.ONE, NOTE, null);

            verify(noteService).createNote(any(), anyLong(), any(), any(), eq(List.of("wire-transfer")));
        }

        @Test
        void customerCannotWire() {
            assertThrows(AuthException.class,
                    () -> service.wireTransfer(alice, FROM_ID, TO_ID, BigDecimal.ONE, NOTE, List.of()));
            verifyNoInteractions(accountService, accountDAO, transactionDAO, logDAO, noteService);
        }

        @Test
        void noteIsRequiredBeforeMoneyMoves() {
            for (String blank : new String[]{null, "", "   "}) {
                assertThrows(ValidationException.class,
                        () -> service.wireTransfer(employee, FROM_ID, TO_ID, BigDecimal.ONE, blank, List.of()));
            }
            verifyNoInteractions(accountService, accountDAO, transactionDAO, logDAO, noteService);
        }

        @Test
        void blankTagIsRejectedBeforeMoneyMoves() {
            assertThrows(ValidationException.class,
                    () -> service.wireTransfer(employee, FROM_ID, TO_ID, BigDecimal.ONE, NOTE, List.of("  ")));
            verifyNoInteractions(accountService, accountDAO, transactionDAO, logDAO, noteService);
        }

        @Test
        void sameAccountIsRejected() {
            assertThrows(ValidationException.class,
                    () -> service.wireTransfer(employee, FROM_ID, FROM_ID, BigDecimal.ONE, NOTE, List.of()));
            verifyNoInteractions(accountService, accountDAO, transactionDAO);
        }

        @Test
        void insufficientFundsWritesNoLogOrNote() {
            wireAccounts("5.00");

            assertThrows(InvalidOperationException.class,
                    () -> service.wireTransfer(employee, FROM_ID, TO_ID, BigDecimal.TEN, NOTE, List.of()));
            verifyNoInteractions(accountDAO, transactionDAO, logDAO, noteService);
        }

        @Test
        void failedNoteBecomesWarningAndMoneyStaysMoved() {
            wireAccounts("100.00");
            recordsSucceed();
            when(logDAO.create(any())).thenReturn(true);
            when(noteService.createNote(any(), anyLong(), any(), any(), any()))
                    .thenThrow(new DataAccessException("The note could not be saved, please try again."));

            Result<List<Transaction>> result =
                    service.wireTransfer(employee, FROM_ID, TO_ID, BigDecimal.TEN, NOTE, List.of());

            assertEquals(2, result.value().size());
            assertEquals(1, result.warnings().size());
            assertTrue(result.warnings().get(0).contains("note could not be saved"));
            verify(accountDAO, times(2)).update(any());
        }

        @Test
        void failedLogBecomesWarningAndMoneyStaysMoved() {
            wireAccounts("100.00");
            recordsSucceed();
            when(logDAO.create(any())).thenThrow(new RuntimeException("mongo down"));
            notesSucceed();

            Result<List<Transaction>> result =
                    service.wireTransfer(employee, FROM_ID, TO_ID, BigDecimal.TEN, NOTE, List.of());

            assertEquals(2, result.value().size());
            assertEquals(List.of(ActivityRecorder.LOG_FAILED), result.warnings());
        }

        @Test
        void noteServiceWarningsArePassedOn() {
            wireAccounts("100.00");
            recordsSucceed();
            when(logDAO.create(any())).thenReturn(true);
            when(noteService.createNote(any(), anyLong(), any(), any(), any()))
                    .thenReturn(new Result<>(null, List.of(ActivityRecorder.LOG_FAILED)));

            Result<List<Transaction>> result =
                    service.wireTransfer(employee, FROM_ID, TO_ID, BigDecimal.TEN, NOTE, List.of());

            assertEquals(List.of(ActivityRecorder.LOG_FAILED), result.warnings());
        }
    }

    @Nested
    class History {
        private final Instant start = Instant.parse("2026-01-01T00:00:00Z");
        private final Instant end = Instant.parse("2026-02-01T00:00:00Z");

        private void viewable(User caller, List<String> warnings) {
            when(accountService.getAccount(caller, FROM_ID))
                    .thenReturn(new Result<>(account(FROM_ID, alice, "0.00"), warnings));
        }

        @Test
        void returnsAccountTransactions() {
            viewable(alice, List.of());
            List<Transaction> all = List.of(at(start, Transaction.Type.DEPOSIT), at(end, Transaction.Type.WITHDRAW));
            when(transactionDAO.findByAccountId(FROM_ID)).thenReturn(all);

            Result<List<Transaction>> result = service.getHistory(alice, FROM_ID);

            assertEquals(all, result.value());
            assertEquals(List.of(), result.warnings());
        }

        @Test
        void employeeViewLogWarningsArePassedOn() {
            viewable(employee, List.of(ActivityRecorder.LOG_FAILED));
            when(transactionDAO.findByAccountId(FROM_ID)).thenReturn(List.of());

            assertEquals(List.of(ActivityRecorder.LOG_FAILED), service.getHistory(employee, FROM_ID).warnings());
        }

        @Test
        void deniedAccessDoesNotQueryTransactions() {
            when(accountService.getAccount(bob, FROM_ID)).thenThrow(new AuthException("You do not have access"));

            assertThrows(AuthException.class, () -> service.getHistory(bob, FROM_ID));
            verifyNoInteractions(transactionDAO);
        }

        @Test
        void dateFilterIncludesStartAndExcludesEnd() {
            viewable(alice, List.of());
            Transaction before = at(start.minusSeconds(1), Transaction.Type.DEPOSIT);
            Transaction atStart = at(start, Transaction.Type.DEPOSIT);
            Transaction inside = at(start.plus(Duration.ofDays(3)), Transaction.Type.WITHDRAW);
            Transaction atEnd = at(end, Transaction.Type.DEPOSIT);
            when(transactionDAO.findByAccountId(FROM_ID)).thenReturn(List.of(atEnd, inside, atStart, before));

            assertEquals(List.of(inside, atStart), service.getHistory(alice, FROM_ID, start, end).value());
        }

        @Test
        void invalidDateRangeIsRejected() {
            assertThrows(ValidationException.class, () -> service.getHistory(alice, FROM_ID, end, start));
            assertThrows(ValidationException.class, () -> service.getHistory(alice, FROM_ID, null, end));
            assertThrows(ValidationException.class, () -> service.getHistory(alice, FROM_ID, start, null));
            verifyNoInteractions(accountService, transactionDAO);
        }

        @Test
        void typeFilterKeepsOnlyThatType() {
            viewable(alice, List.of());
            Transaction deposit = at(start, Transaction.Type.DEPOSIT);
            Transaction withdrawal = at(end, Transaction.Type.WITHDRAW);
            when(transactionDAO.findByAccountId(FROM_ID)).thenReturn(List.of(withdrawal, deposit));

            assertEquals(List.of(deposit), service.getHistory(alice, FROM_ID, Transaction.Type.DEPOSIT).value());
        }

        @Test
        void missingTypeIsRejected() {
            assertThrows(ValidationException.class,
                    () -> service.getHistory(alice, FROM_ID, (Transaction.Type) null));
            verifyNoInteractions(accountService, transactionDAO);
        }
    }
}
