package service;

import dao.ActivityLogDAO;
import dao.BankAccountDAO;
import dao.UserDAO;
import exception.AuthException;
import exception.DataAccessException;
import exception.InvalidOperationException;
import exception.NotFoundException;
import exception.ValidationException;
import model.AccountNote;
import model.ActivityLog;
import model.BankAccount;
import model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class AccountServiceTest {

    private FakeUserDAO userDAO;
    private FakeBankAccountDAO accountDAO;
    private FakeActivityLogDAO logDAO;
    private FakeNoteService noteService;
    private AccountService service;

    private User alice;
    private User bob;
    private User employee;

    @BeforeEach
    void setUp() {
        userDAO = new FakeUserDAO();
        accountDAO = new FakeBankAccountDAO();
        logDAO = new FakeActivityLogDAO();
        AuthService authService = new AuthService(userDAO);
        noteService = new FakeNoteService(authService);
        service = new AccountService(accountDAO, userDAO, logDAO, authService, noteService);

        alice = userDAO.add(1, "alice", User.Type.CUSTOMER);
        bob = userDAO.add(2, "bob", User.Type.CUSTOMER);
        employee = userDAO.add(3, "emp", User.Type.EMPLOYEE);
    }

    private BankAccount seed(User owner, BankAccount.Status status, String balance) {
        return accountDAO.seed(owner, BankAccount.Type.CHECKING, status, new BigDecimal(balance));
    }

    private BankAccount.Status storedStatus(long id) {
        return accountDAO.findById(id).orElseThrow().status;
    }

    @Nested
    class OpenAccount {
        @Test
        void customerOpensCheckingAccount() {
            BankAccount account = service.openAccount(alice, BankAccount.Type.CHECKING);

            assertTrue(account.getId() > 0);
            assertEquals(BankAccount.Type.CHECKING, account.type);
            assertEquals(BankAccount.Status.ACTIVE, account.status);
            assertEquals(0, account.getBalance().signum());
            assertEquals(alice.id(), account.getUser().id());
        }

        @Test
        void customerOpensSavingsAccount() {
            BankAccount account = service.openAccount(alice, BankAccount.Type.SAVINGS);

            assertEquals(BankAccount.Type.SAVINGS, account.type);
            assertTrue(accountDAO.findById(account.getId()).isPresent());
        }

        @Test
        void employeeCannotOpenAccount() {
            assertThrows(AuthException.class, () -> service.openAccount(employee, BankAccount.Type.CHECKING));
            assertTrue(accountDAO.findAll().isEmpty());
        }

        @Test
        void missingTypeIsRejected() {
            assertThrows(ValidationException.class, () -> service.openAccount(alice, null));
        }

        @Test
        void nullUserIsRejected() {
            assertThrows(AuthException.class, () -> service.openAccount(null, BankAccount.Type.CHECKING));
        }

        @Test
        void unknownUserIsRejected() {
            User ghost = new User(99, new User.Name("G", "H"), new User.Credentials("ghost", "x"), User.Type.CUSTOMER);
            assertThrows(NotFoundException.class, () -> service.openAccount(ghost, BankAccount.Type.CHECKING));
        }

        @Test
        void accountIsOwnedByStoredUserNotCallerSuppliedId() {
            User forged = new User(bob.id(), alice.name(), alice.credentials(), User.Type.CUSTOMER);

            BankAccount account = service.openAccount(forged, BankAccount.Type.CHECKING);

            assertEquals(alice.id(), account.getUser().id());
        }

        @Test
        void failedCreateThrowsDataAccessException() {
            accountDAO.failCreate = true;
            assertThrows(DataAccessException.class, () -> service.openAccount(alice, BankAccount.Type.CHECKING));
        }
    }

    @Nested
    class GetAccounts {
        @Test
        void returnsOnlyCustomersOwnAccounts() {
            BankAccount a1 = seed(alice, BankAccount.Status.ACTIVE, "10");
            BankAccount a2 = seed(alice, BankAccount.Status.FROZEN, "0");
            seed(bob, BankAccount.Status.ACTIVE, "5");

            List<Long> ids = service.getAccounts(alice).stream().map(BankAccount::getId).toList();

            assertEquals(List.of(a1.getId(), a2.getId()), ids);
        }

        @Test
        void employeeCannotUseCustomerListing() {
            assertThrows(AuthException.class, () -> service.getAccounts(employee));
        }
    }

    @Nested
    class GetAccount {
        @Test
        void ownerCanViewWithoutActivityLog() {
            BankAccount account = seed(alice, BankAccount.Status.ACTIVE, "25");

            Result<BankAccount> result = service.getAccount(alice, account.getId());

            assertEquals(account.getId(), result.value().getId());
            assertEquals(new BigDecimal("25"), result.value().getBalance());
            assertTrue(result.warnings().isEmpty());
            assertTrue(logDAO.logs.isEmpty());
        }

        @Test
        void otherCustomerIsDenied() {
            BankAccount account = seed(alice, BankAccount.Status.ACTIVE, "25");
            assertThrows(AuthException.class, () -> service.getAccount(bob, account.getId()));
        }

        @Test
        void forgedIdDoesNotGrantAccess() {
            BankAccount account = seed(alice, BankAccount.Status.ACTIVE, "25");
            User forged = new User(alice.id(), bob.name(), bob.credentials(), User.Type.CUSTOMER);

            assertThrows(AuthException.class, () -> service.getAccount(forged, account.getId()));
        }

        @Test
        void forgedEmployeeRoleDoesNotGrantAccess() {
            BankAccount account = seed(alice, BankAccount.Status.ACTIVE, "25");
            User forged = new User(bob.id(), bob.name(), bob.credentials(), User.Type.EMPLOYEE);

            assertThrows(AuthException.class, () -> service.getAccount(forged, account.getId()));
        }

        @Test
        void employeeCanViewAndIsLogged() {
            BankAccount account = seed(alice, BankAccount.Status.ACTIVE, "25");

            Result<BankAccount> result = service.getAccount(employee, account.getId());

            assertEquals(account.getId(), result.value().getId());
            assertTrue(result.warnings().isEmpty());
            ActivityLog log = logDAO.only();
            assertEquals(ActivityLog.ActionType.ACCOUNT_VIEW, log.actionType());
            assertEquals(employee.id(), log.employeeId());
            assertEquals(account.getId(), log.bankAccountId());
            assertEquals(alice.id(), log.customerId());
        }

        @Test
        void logFailureStillReturnsAccountWithWarning() {
            BankAccount account = seed(alice, BankAccount.Status.ACTIVE, "25");
            logDAO.fail = true;

            Result<BankAccount> result = service.getAccount(employee, account.getId());

            assertEquals(account.getId(), result.value().getId());
            assertEquals(1, result.warnings().size());
        }

        @Test
        void missingAccountThrowsNotFound() {
            assertThrows(NotFoundException.class, () -> service.getAccount(alice, 404));
        }
    }

    @Nested
    class GetActiveAccount {
        @Test
        void ownerGetsActiveAccount() {
            BankAccount account = seed(alice, BankAccount.Status.ACTIVE, "10");
            assertEquals(account.getId(), service.getActiveAccount(alice, account.getId()).getId());
        }

        @Test
        void employeeGetsActiveAccount() {
            BankAccount account = seed(alice, BankAccount.Status.ACTIVE, "10");
            assertEquals(account.getId(), service.getActiveAccount(employee, account.getId()).getId());
        }

        @Test
        void frozenAccountTellsCustomerToContactBank() {
            BankAccount account = seed(alice, BankAccount.Status.FROZEN, "10");

            InvalidOperationException e = assertThrows(InvalidOperationException.class,
                    () -> service.getActiveAccount(alice, account.getId()));
            assertTrue(e.getMessage().contains("contact the bank"));
        }

        @Test
        void frozenAccountIsRejectedForEmployee() {
            BankAccount account = seed(alice, BankAccount.Status.FROZEN, "10");
            assertThrows(InvalidOperationException.class, () -> service.getActiveAccount(employee, account.getId()));
        }

        @Test
        void closedAccountIsRejected() {
            BankAccount account = seed(alice, BankAccount.Status.CLOSED, "0");
            assertThrows(InvalidOperationException.class, () -> service.getActiveAccount(alice, account.getId()));
        }

        @Test
        void otherCustomerIsDenied() {
            BankAccount account = seed(alice, BankAccount.Status.ACTIVE, "10");
            assertThrows(AuthException.class, () -> service.getActiveAccount(bob, account.getId()));
        }

        @Test
        void doesNotWriteActivityLog() {
            BankAccount account = seed(alice, BankAccount.Status.ACTIVE, "10");
            service.getActiveAccount(employee, account.getId());
            assertTrue(logDAO.logs.isEmpty());
        }
    }

    @Nested
    class GetTransferTarget {
        @Test
        void customerCanTargetAnotherCustomersActiveAccount() {
            BankAccount target = seed(bob, BankAccount.Status.ACTIVE, "0");
            assertEquals(target.getId(), service.getTransferTarget(alice, target.getId()).getId());
        }

        @Test
        void frozenTargetIsRejected() {
            BankAccount target = seed(bob, BankAccount.Status.FROZEN, "0");
            assertThrows(InvalidOperationException.class, () -> service.getTransferTarget(alice, target.getId()));
        }

        @Test
        void closedTargetIsRejected() {
            BankAccount target = seed(bob, BankAccount.Status.CLOSED, "0");
            assertThrows(InvalidOperationException.class, () -> service.getTransferTarget(alice, target.getId()));
        }

        @Test
        void missingTargetThrowsNotFound() {
            assertThrows(NotFoundException.class, () -> service.getTransferTarget(alice, 404));
        }

        @Test
        void requiresLoggedInUser() {
            BankAccount target = seed(bob, BankAccount.Status.ACTIVE, "0");
            assertThrows(AuthException.class, () -> service.getTransferTarget(null, target.getId()));
        }
    }

    @Nested
    class FindCustomer {
        @Test
        void employeeFindsCustomerByUsername() {
            assertEquals(alice.id(), service.findCustomer(employee, "alice").id());
        }

        @Test
        void usernameIsTrimmed() {
            assertEquals(alice.id(), service.findCustomer(employee, "  alice ").id());
        }

        @Test
        void blankUsernameIsRejected() {
            assertThrows(ValidationException.class, () -> service.findCustomer(employee, "  "));
            assertThrows(ValidationException.class, () -> service.findCustomer(employee, null));
        }

        @Test
        void unknownUsernameThrowsNotFound() {
            assertThrows(NotFoundException.class, () -> service.findCustomer(employee, "nobody"));
        }

        @Test
        void employeeUsernameIsNotReturnedAsCustomer() {
            assertThrows(NotFoundException.class, () -> service.findCustomer(employee, "emp"));
        }

        @Test
        void customerCannotSearch() {
            assertThrows(AuthException.class, () -> service.findCustomer(alice, "bob"));
        }
    }

    @Nested
    class GetAccountsForCustomer {
        @Test
        void employeeSeesCustomersAccountsAndIsLogged() {
            BankAccount a1 = seed(alice, BankAccount.Status.ACTIVE, "10");
            seed(bob, BankAccount.Status.ACTIVE, "10");

            Result<List<BankAccount>> result = service.getAccountsForCustomer(employee, alice.id());

            assertEquals(List.of(a1.getId()), result.value().stream().map(BankAccount::getId).toList());
            assertTrue(result.warnings().isEmpty());
            ActivityLog log = logDAO.only();
            assertEquals(ActivityLog.ActionType.ACCOUNT_VIEW, log.actionType());
            assertEquals(alice.id(), log.customerId());
            assertNull(log.bankAccountId());
        }

        @Test
        void nonCustomerIdThrowsNotFound() {
            assertThrows(NotFoundException.class, () -> service.getAccountsForCustomer(employee, employee.id()));
            assertThrows(NotFoundException.class, () -> service.getAccountsForCustomer(employee, 404));
        }

        @Test
        void customerCannotUse() {
            assertThrows(AuthException.class, () -> service.getAccountsForCustomer(alice, bob.id()));
        }

        @Test
        void logFailureReturnsWarning() {
            logDAO.fail = true;
            Result<List<BankAccount>> result = service.getAccountsForCustomer(employee, alice.id());
            assertEquals(1, result.warnings().size());
        }
    }

    @Nested
    class GetAllAccounts {
        @Test
        void employeeSeesAllAccountsAndIsLogged() {
            seed(alice, BankAccount.Status.ACTIVE, "10");
            seed(bob, BankAccount.Status.CLOSED, "0");

            Result<List<BankAccount>> result = service.getAllAccounts(employee);

            assertEquals(2, result.value().size());
            assertEquals(ActivityLog.ActionType.ACCOUNT_VIEW, logDAO.only().actionType());
        }

        @Test
        void customerCannotUse() {
            assertThrows(AuthException.class, () -> service.getAllAccounts(alice));
        }
    }

    @Nested
    class FreezeAccount {
        @Test
        void employeeFreezesActiveAccountWithNoteAndLog() {
            BankAccount account = seed(alice, BankAccount.Status.ACTIVE, "10");

            Result<BankAccount> result = service.freezeAccount(employee, account.getId(),
                    "Possible compromise", List.of("suspicious-activity"));

            assertEquals(BankAccount.Status.FROZEN, result.value().status);
            assertEquals(BankAccount.Status.FROZEN, storedStatus(account.getId()));
            assertTrue(result.warnings().isEmpty());

            ActivityLog log = logDAO.only();
            assertEquals(ActivityLog.ActionType.ACCOUNT_FREEZE, log.actionType());
            assertEquals(account.getId(), log.bankAccountId());
            assertEquals(alice.id(), log.customerId());

            FakeNoteService.Call note = noteService.only();
            assertEquals(account.getId(), note.accountId());
            assertEquals("Possible compromise", note.text());
            assertEquals(List.of("account-frozen", "suspicious-activity"), note.tags());
            assertEquals(employee.id(), note.employee().id());
        }

        @Test
        void nullTagsStillAddsStatusTag() {
            BankAccount account = seed(alice, BankAccount.Status.ACTIVE, "10");
            service.freezeAccount(employee, account.getId(), "Reason", null);
            assertEquals(List.of("account-frozen"), noteService.only().tags());
        }

        @Test
        void noteIsRequired() {
            BankAccount account = seed(alice, BankAccount.Status.ACTIVE, "10");

            assertThrows(ValidationException.class, () -> service.freezeAccount(employee, account.getId(), " ", null));
            assertThrows(ValidationException.class, () -> service.freezeAccount(employee, account.getId(), null, null));
            assertEquals(BankAccount.Status.ACTIVE, storedStatus(account.getId()));
            assertTrue(logDAO.logs.isEmpty());
        }

        @Test
        void alreadyFrozenIsRejected() {
            BankAccount account = seed(alice, BankAccount.Status.FROZEN, "10");
            assertThrows(InvalidOperationException.class,
                    () -> service.freezeAccount(employee, account.getId(), "Reason", null));
        }

        @Test
        void closedAccountCannotBeFrozen() {
            BankAccount account = seed(alice, BankAccount.Status.CLOSED, "0");
            assertThrows(InvalidOperationException.class,
                    () -> service.freezeAccount(employee, account.getId(), "Reason", null));
        }

        @Test
        void customerCannotFreezeEvenOwnAccount() {
            BankAccount account = seed(alice, BankAccount.Status.ACTIVE, "10");

            assertThrows(AuthException.class, () -> service.freezeAccount(alice, account.getId(), "Reason", null));
            assertEquals(BankAccount.Status.ACTIVE, storedStatus(account.getId()));
        }

        @Test
        void missingAccountThrowsNotFound() {
            assertThrows(NotFoundException.class, () -> service.freezeAccount(employee, 404, "Reason", null));
        }

        @Test
        void logFailureKeepsFreezeAndWarns() {
            BankAccount account = seed(alice, BankAccount.Status.ACTIVE, "10");
            logDAO.fail = true;

            Result<BankAccount> result = service.freezeAccount(employee, account.getId(), "Reason", null);

            assertEquals(BankAccount.Status.FROZEN, storedStatus(account.getId()));
            assertEquals(1, result.warnings().size());
        }

        @Test
        void noteFailureKeepsFreezeAndWarns() {
            BankAccount account = seed(alice, BankAccount.Status.ACTIVE, "10");
            noteService.fail = true;

            Result<BankAccount> result = service.freezeAccount(employee, account.getId(), "Reason", null);

            assertEquals(BankAccount.Status.FROZEN, storedStatus(account.getId()));
            assertEquals(1, result.warnings().size());
            assertTrue(result.warnings().get(0).contains("note"));
        }

        @Test
        void logAndNoteFailuresBothWarn() {
            BankAccount account = seed(alice, BankAccount.Status.ACTIVE, "10");
            logDAO.fail = true;
            noteService.fail = true;

            Result<BankAccount> result = service.freezeAccount(employee, account.getId(), "Reason", null);

            assertEquals(BankAccount.Status.FROZEN, storedStatus(account.getId()));
            assertEquals(2, result.warnings().size());
        }
    }

    @Nested
    class UnfreezeAccount {
        @Test
        void employeeUnfreezesWithNoteAndLog() {
            BankAccount account = seed(alice, BankAccount.Status.FROZEN, "10");

            Result<BankAccount> result = service.unfreezeAccount(employee, account.getId(),
                    "Review complete, no fraud", List.of("resolved"));

            assertEquals(BankAccount.Status.ACTIVE, storedStatus(account.getId()));
            assertTrue(result.warnings().isEmpty());
            assertEquals(ActivityLog.ActionType.ACCOUNT_UNFREEZE, logDAO.only().actionType());
            assertEquals(List.of("account-unfrozen", "resolved"), noteService.only().tags());
        }

        @Test
        void noteIsRequired() {
            BankAccount account = seed(alice, BankAccount.Status.FROZEN, "10");

            assertThrows(ValidationException.class, () -> service.unfreezeAccount(employee, account.getId(), "", null));
            assertEquals(BankAccount.Status.FROZEN, storedStatus(account.getId()));
            assertTrue(logDAO.logs.isEmpty());
            assertTrue(noteService.calls.isEmpty());
        }

        @Test
        void activeAccountCannotBeUnfrozen() {
            BankAccount account = seed(alice, BankAccount.Status.ACTIVE, "10");
            assertThrows(InvalidOperationException.class,
                    () -> service.unfreezeAccount(employee, account.getId(), "Outcome", null));
        }

        @Test
        void closedAccountCannotBeUnfrozen() {
            BankAccount account = seed(alice, BankAccount.Status.CLOSED, "0");
            assertThrows(InvalidOperationException.class,
                    () -> service.unfreezeAccount(employee, account.getId(), "Outcome", null));
        }

        @Test
        void customerCannotUnfreeze() {
            BankAccount account = seed(alice, BankAccount.Status.FROZEN, "10");

            assertThrows(AuthException.class, () -> service.unfreezeAccount(alice, account.getId(), "Outcome", null));
            assertEquals(BankAccount.Status.FROZEN, storedStatus(account.getId()));
        }

        @Test
        void noteFailureKeepsUnfreezeAndWarns() {
            BankAccount account = seed(alice, BankAccount.Status.FROZEN, "10");
            noteService.fail = true;

            Result<BankAccount> result = service.unfreezeAccount(employee, account.getId(), "Outcome", null);

            assertEquals(BankAccount.Status.ACTIVE, storedStatus(account.getId()));
            assertEquals(1, result.warnings().size());
        }
    }

    @Nested
    class CloseAccount {
        @Test
        void ownerClosesEmptyAccount() {
            BankAccount account = seed(alice, BankAccount.Status.ACTIVE, "0.00");

            BankAccount closed = service.closeAccount(alice, account.getId());

            assertEquals(BankAccount.Status.CLOSED, closed.status);
            assertEquals(BankAccount.Status.CLOSED, storedStatus(account.getId()));
        }

        @Test
        void accountWithBalanceCannotBeClosed() {
            BankAccount account = seed(alice, BankAccount.Status.ACTIVE, "0.01");

            assertThrows(InvalidOperationException.class, () -> service.closeAccount(alice, account.getId()));
            assertEquals(BankAccount.Status.ACTIVE, storedStatus(account.getId()));
        }

        @Test
        void alreadyClosedIsRejected() {
            BankAccount account = seed(alice, BankAccount.Status.CLOSED, "0");
            assertThrows(InvalidOperationException.class, () -> service.closeAccount(alice, account.getId()));
        }

        @Test
        void customerCannotCloseFrozenAccount() {
            BankAccount account = seed(alice, BankAccount.Status.FROZEN, "0");

            assertThrows(InvalidOperationException.class, () -> service.closeAccount(alice, account.getId()));
            assertEquals(BankAccount.Status.FROZEN, storedStatus(account.getId()));
        }

        @Test
        void employeeCanCloseFrozenEmptyAccount() {
            BankAccount account = seed(alice, BankAccount.Status.FROZEN, "0");

            service.closeAccount(employee, account.getId());

            assertEquals(BankAccount.Status.CLOSED, storedStatus(account.getId()));
        }

        @Test
        void otherCustomerCannotClose() {
            BankAccount account = seed(alice, BankAccount.Status.ACTIVE, "0");

            assertThrows(AuthException.class, () -> service.closeAccount(bob, account.getId()));
            assertEquals(BankAccount.Status.ACTIVE, storedStatus(account.getId()));
        }

        @Test
        void missingAccountThrowsNotFound() {
            assertThrows(NotFoundException.class, () -> service.closeAccount(alice, 404));
        }
    }


    // fakes //

    static class FakeUserDAO implements UserDAO {
        private final Map<Long, User> users = new LinkedHashMap<>();

        User add(long id, String username, User.Type type) {
            User user = new User(id, new User.Name(username, "Test"), new User.Credentials(username, "hash"), type);
            users.put(id, user);
            return user;
        }

        @Override public boolean create(User u) { users.put((long) users.size() + 1, u); return true; }
        @Override public Optional<User> findById(long id) { return Optional.ofNullable(users.get(id)); }
        @Override public Optional<User> findByUsername(String username) {
            return users.values().stream().filter(u -> u.credentials().username().equals(username)).findFirst();
        }
        @Override public List<User> findAll() { return new ArrayList<>(users.values()); }
        @Override public void update(User u) { users.put(u.id(), u); }
        @Override public void delete(User u) { users.remove(u.id()); }
    }

    // stores copies so tests only see changes that were persisted through update()
    static class FakeBankAccountDAO implements BankAccountDAO {
        private final Map<Long, BankAccount> accounts = new LinkedHashMap<>();
        private long nextId = 100;
        boolean failCreate;

        BankAccount seed(User owner, BankAccount.Type type, BankAccount.Status status, BigDecimal balance) {
            BankAccount account = new BankAccount(owner, nextId++, type.name(), balance, status);
            accounts.put(account.getId(), copy(account));
            return copy(account);
        }

        @Override public BankAccount create(BankAccount a) {
            if (failCreate) return null;
            return seed(a.getUser(), a.type, a.status, a.getBalance());
        }
        @Override public Optional<BankAccount> findById(long id) {
            return Optional.ofNullable(accounts.get(id)).map(FakeBankAccountDAO::copy);
        }
        @Override public List<BankAccount> findByUserId(long id) {
            return accounts.values().stream().filter(a -> a.getUser().id() == id).map(FakeBankAccountDAO::copy).toList();
        }
        @Override public List<BankAccount> findAll() {
            return accounts.values().stream().map(FakeBankAccountDAO::copy).toList();
        }
        @Override public void update(BankAccount a) {
            if (!accounts.containsKey(a.getId())) throw new RuntimeException("not found");
            accounts.put(a.getId(), copy(a));
        }
        @Override public void delete(BankAccount a) { accounts.remove(a.getId()); }

        private static BankAccount copy(BankAccount a) {
            return new BankAccount(a.getUser(), a.getId(), a.type.name(), a.getBalance(), a.status);
        }
    }

    static class FakeActivityLogDAO implements ActivityLogDAO {
        final List<ActivityLog> logs = new ArrayList<>();
        boolean fail;

        ActivityLog only() {
            assertEquals(1, logs.size());
            return logs.get(0);
        }

        @Override public boolean create(ActivityLog log) {
            if (fail) throw new RuntimeException("mongo down");
            return logs.add(log);
        }
        @Override public List<ActivityLog> filterByBankAccount(long id) { return List.of(); }
        @Override public List<ActivityLog> filterByEmployee(long id) { return List.of(); }
        @Override public List<ActivityLog> filter(ActivityLog.ActionType type) { return List.of(); }
        @Override public List<ActivityLog> filter(Instant start, Instant end) { return List.of(); }
        @Override public void delete(ActivityLog log) { }
        @Override public void deleteAll(long id) { }
    }

    static class FakeNoteService extends NoteService {
        record Call(User employee, long accountId, String text, Long transactionId, List<String> tags) {}

        final List<Call> calls = new ArrayList<>();
        boolean fail;

        FakeNoteService(AuthService authService) {
            super(null, null, null, authService);
        }

        Call only() {
            assertEquals(1, calls.size());
            return calls.get(0);
        }

        @Override
        public AccountNote createNote(User employee, long accountId, String text, Long transactionId, List<String> tags) {
            if (fail) throw new RuntimeException("mongo down");
            calls.add(new Call(employee, accountId, text, transactionId, List.copyOf(tags)));
            return new AccountNote(null, accountId, employee.id(), text, Instant.now(), transactionId, tags);
        }
    }
}
