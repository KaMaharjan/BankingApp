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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AccountServiceTest {

    private static final long ACCOUNT_ID = 100;
    private static final String NOTE_FAILED = "note could not be saved";

    @Mock private BankAccountDAO accountDAO;
    @Mock private UserDAO userDAO;
    @Mock private ActivityLogDAO logDAO;
    @Mock private NoteService noteService;

    private AccountService service;
    private User alice;
    private User bob;
    private User employee;

    @BeforeEach
    void setUp() {
        alice = user(1, "alice", User.Type.CUSTOMER);
        bob = user(2, "bob", User.Type.CUSTOMER);
        employee = user(3, "emp", User.Type.EMPLOYEE);

        // real AuthService so role checks run as they do in the app; lenient since not every test logs in
        lenient().when(userDAO.findById(alice.id())).thenReturn(Optional.of(alice));
        lenient().when(userDAO.findById(bob.id())).thenReturn(Optional.of(bob));
        lenient().when(userDAO.findById(employee.id())).thenReturn(Optional.of(employee));

        service = new AccountService(accountDAO, userDAO, logDAO, new AuthService(userDAO), noteService);
    }

    private static User user(long id, String username, User.Type type) {
        return new User(id, new User.Name(username, "Test"), new User.Credentials(username, "hash"), type);
    }

    private BankAccount stored(User owner, BankAccount.Status status, String balance) {
        BankAccount account = new BankAccount(owner, ACCOUNT_ID, "checking", new BigDecimal(balance), status);
        when(accountDAO.findById(ACCOUNT_ID)).thenReturn(Optional.of(account));
        return account;
    }

    private void logsSucceed() {
        when(logDAO.create(any())).thenReturn(true);
    }

    private void notesSucceed() {
        when(noteService.createNote(any(), anyLong(), any(), any(), any())).thenReturn(new Result<>(null, List.of()));
    }

    private ActivityLog loggedEntry() {
        ArgumentCaptor<ActivityLog> captor = ArgumentCaptor.forClass(ActivityLog.class);
        verify(logDAO).create(captor.capture());
        return captor.getValue();
    }

    private BankAccount.Status savedStatus() {
        ArgumentCaptor<BankAccount> captor = ArgumentCaptor.forClass(BankAccount.class);
        verify(accountDAO).update(captor.capture());
        return captor.getValue().status;
    }

    @Nested
    class OpenAccount {
        private BankAccount created(BankAccount.Type type) {
            BankAccount saved = new BankAccount(alice, ACCOUNT_ID, type.name(), BigDecimal.ZERO, BankAccount.Status.ACTIVE);
            when(accountDAO.create(any())).thenReturn(saved);
            when(accountDAO.findById(ACCOUNT_ID)).thenReturn(Optional.of(saved));
            return saved;
        }

        @Test
        void customerOpensActiveCheckingAccountWithZeroBalance() {
            BankAccount saved = created(BankAccount.Type.CHECKING);

            BankAccount result = service.openAccount(alice, BankAccount.Type.CHECKING);

            assertSame(saved, result);
            ArgumentCaptor<BankAccount> captor = ArgumentCaptor.forClass(BankAccount.class);
            verify(accountDAO).create(captor.capture());
            BankAccount sent = captor.getValue();
            assertEquals(BankAccount.Type.CHECKING, sent.type);
            assertEquals(BankAccount.Status.ACTIVE, sent.status);
            assertEquals(0, sent.getBalance().signum());
            assertEquals(alice, sent.getUser());
        }

        @Test
        void customerOpensSavingsAccount() {
            created(BankAccount.Type.SAVINGS);

            assertEquals(BankAccount.Type.SAVINGS, service.openAccount(alice, BankAccount.Type.SAVINGS).type);
        }

        @Test
        void ownerIsStoredUserNotCallerSuppliedDetails() {
            created(BankAccount.Type.CHECKING);
            User forged = new User(alice.id(), bob.name(), bob.credentials(), User.Type.CUSTOMER);

            service.openAccount(forged, BankAccount.Type.CHECKING);

            ArgumentCaptor<BankAccount> captor = ArgumentCaptor.forClass(BankAccount.class);
            verify(accountDAO).create(captor.capture());
            assertEquals(alice, captor.getValue().getUser());
        }

        @Test
        void employeeCannotOpenAccount() {
            assertThrows(AuthException.class, () -> service.openAccount(employee, BankAccount.Type.CHECKING));
            verifyNoInteractions(accountDAO);
        }

        @Test
        void missingTypeIsRejected() {
            assertThrows(ValidationException.class, () -> service.openAccount(alice, null));
            verifyNoInteractions(accountDAO);
        }

        @Test
        void nullUserIsRejected() {
            assertThrows(AuthException.class, () -> service.openAccount(null, BankAccount.Type.CHECKING));
        }

        @Test
        void unknownUserIsRejected() {
            User ghost = user(99, "ghost", User.Type.CUSTOMER);
            assertThrows(NotFoundException.class, () -> service.openAccount(ghost, BankAccount.Type.CHECKING));
        }

        @Test
        void failedCreateThrowsDataAccessException() {
            when(accountDAO.create(any())).thenReturn(null);
            assertThrows(DataAccessException.class, () -> service.openAccount(alice, BankAccount.Type.CHECKING));
        }

        @Test
        void createdAccountMissingOnReloadThrowsDataAccessException() {
            when(accountDAO.create(any())).thenReturn(
                    new BankAccount(alice, ACCOUNT_ID, "checking", BigDecimal.ZERO, BankAccount.Status.ACTIVE));
            when(accountDAO.findById(ACCOUNT_ID)).thenReturn(Optional.empty());

            assertThrows(DataAccessException.class, () -> service.openAccount(alice, BankAccount.Type.CHECKING));
        }
    }

    @Nested
    class GetAccounts {
        @Test
        void returnsAccountsForStoredCustomerId() {
            List<BankAccount> accounts = List.of(
                    new BankAccount(alice, 1, "checking", BigDecimal.ONE, BankAccount.Status.ACTIVE));
            when(accountDAO.findByUserId(alice.id())).thenReturn(accounts);
            User forged = new User(alice.id(), bob.name(), bob.credentials(), User.Type.CUSTOMER);

            assertEquals(accounts, service.getAccounts(forged));
            verify(accountDAO, never()).findByUserId(bob.id());
        }

        @Test
        void employeeCannotUseCustomerListing() {
            assertThrows(AuthException.class, () -> service.getAccounts(employee));
            verifyNoInteractions(accountDAO);
        }
    }

    @Nested
    class GetAccount {
        @Test
        void ownerCanViewWithoutActivityLog() {
            BankAccount account = stored(alice, BankAccount.Status.ACTIVE, "25");

            Result<BankAccount> result = service.getAccount(alice, ACCOUNT_ID);

            assertSame(account, result.value());
            assertTrue(result.warnings().isEmpty());
            verifyNoInteractions(logDAO);
        }

        @Test
        void otherCustomerIsDenied() {
            stored(alice, BankAccount.Status.ACTIVE, "25");
            assertThrows(AuthException.class, () -> service.getAccount(bob, ACCOUNT_ID));
        }

        @Test
        void forgedUsernameDoesNotGrantAccess() {
            stored(alice, BankAccount.Status.ACTIVE, "25");
            User forged = new User(bob.id(), alice.name(), alice.credentials(), User.Type.CUSTOMER);

            assertThrows(AuthException.class, () -> service.getAccount(forged, ACCOUNT_ID));
        }

        @Test
        void forgedEmployeeRoleDoesNotGrantAccess() {
            stored(alice, BankAccount.Status.ACTIVE, "25");
            User forged = new User(bob.id(), bob.name(), bob.credentials(), User.Type.EMPLOYEE);

            assertThrows(AuthException.class, () -> service.getAccount(forged, ACCOUNT_ID));
        }

        @Test
        void employeeCanViewAndIsLogged() {
            BankAccount account = stored(alice, BankAccount.Status.ACTIVE, "25");
            logsSucceed();

            Result<BankAccount> result = service.getAccount(employee, ACCOUNT_ID);

            assertSame(account, result.value());
            assertTrue(result.warnings().isEmpty());
            ActivityLog log = loggedEntry();
            assertEquals(ActivityLog.ActionType.ACCOUNT_VIEW, log.actionType());
            assertEquals(employee.id(), log.employeeId());
            assertEquals(ACCOUNT_ID, log.bankAccountId());
            assertEquals(alice.id(), log.customerId());
        }

        @Test
        void unacknowledgedLogStillReturnsAccountWithWarning() {
            BankAccount account = stored(alice, BankAccount.Status.ACTIVE, "25");
            when(logDAO.create(any())).thenReturn(false);

            Result<BankAccount> result = service.getAccount(employee, ACCOUNT_ID);

            assertSame(account, result.value());
            assertEquals(List.of(ActivityRecorder.LOG_FAILED), result.warnings());
        }

        @Test
        void throwingLogStillReturnsAccountWithWarning() {
            stored(alice, BankAccount.Status.ACTIVE, "25");
            when(logDAO.create(any())).thenThrow(new RuntimeException("mongo down"));

            assertEquals(List.of(ActivityRecorder.LOG_FAILED), service.getAccount(employee, ACCOUNT_ID).warnings());
        }

        @Test
        void missingAccountThrowsNotFound() {
            assertThrows(NotFoundException.class, () -> service.getAccount(alice, ACCOUNT_ID));
        }
    }

    @Nested
    class GetActiveAccount {
        @Test
        void ownerGetsActiveAccount() {
            BankAccount account = stored(alice, BankAccount.Status.ACTIVE, "10");
            assertSame(account, service.getActiveAccount(alice, ACCOUNT_ID));
        }

        @Test
        void employeeGetsActiveAccountWithoutLogging() {
            BankAccount account = stored(alice, BankAccount.Status.ACTIVE, "10");

            assertSame(account, service.getActiveAccount(employee, ACCOUNT_ID));
            verifyNoInteractions(logDAO);
        }

        @Test
        void frozenAccountTellsCustomerToContactBank() {
            stored(alice, BankAccount.Status.FROZEN, "10");

            InvalidOperationException e = assertThrows(InvalidOperationException.class,
                    () -> service.getActiveAccount(alice, ACCOUNT_ID));
            assertTrue(e.getMessage().contains("contact the bank"));
        }

        @Test
        void frozenAccountIsRejectedForEmployee() {
            stored(alice, BankAccount.Status.FROZEN, "10");

            InvalidOperationException e = assertThrows(InvalidOperationException.class,
                    () -> service.getActiveAccount(employee, ACCOUNT_ID));
            assertTrue(e.getMessage().contains("frozen"));
        }

        @Test
        void closedAccountIsRejected() {
            stored(alice, BankAccount.Status.CLOSED, "0");
            assertThrows(InvalidOperationException.class, () -> service.getActiveAccount(alice, ACCOUNT_ID));
        }

        @Test
        void otherCustomerIsDenied() {
            stored(alice, BankAccount.Status.ACTIVE, "10");
            assertThrows(AuthException.class, () -> service.getActiveAccount(bob, ACCOUNT_ID));
        }

        @Test
        void missingAccountThrowsNotFound() {
            assertThrows(NotFoundException.class, () -> service.getActiveAccount(alice, ACCOUNT_ID));
        }
    }

    @Nested
    class GetTransferTarget {
        @Test
        void customerCanTargetAnotherCustomersActiveAccount() {
            BankAccount target = stored(bob, BankAccount.Status.ACTIVE, "0");
            assertSame(target, service.getTransferTarget(alice, ACCOUNT_ID));
        }

        @Test
        void frozenTargetIsRejected() {
            stored(bob, BankAccount.Status.FROZEN, "0");
            assertThrows(InvalidOperationException.class, () -> service.getTransferTarget(alice, ACCOUNT_ID));
        }

        @Test
        void closedTargetIsRejected() {
            stored(bob, BankAccount.Status.CLOSED, "0");
            assertThrows(InvalidOperationException.class, () -> service.getTransferTarget(alice, ACCOUNT_ID));
        }

        @Test
        void missingTargetThrowsNotFound() {
            assertThrows(NotFoundException.class, () -> service.getTransferTarget(alice, ACCOUNT_ID));
        }

        @Test
        void requiresLoggedInUser() {
            assertThrows(AuthException.class, () -> service.getTransferTarget(null, ACCOUNT_ID));
            verifyNoInteractions(accountDAO);
        }

        @Test
        void unknownUserIsRejected() {
            User ghost = user(99, "ghost", User.Type.CUSTOMER);
            assertThrows(NotFoundException.class, () -> service.getTransferTarget(ghost, ACCOUNT_ID));
            verifyNoInteractions(accountDAO);
        }
    }

    @Nested
    class FindCustomer {
        @BeforeEach
        void stubUsernames() {
            // findCustomer searches by username; role checks still look users up by id
            lenient().when(userDAO.findByUsername("alice")).thenReturn(Optional.of(alice));
            lenient().when(userDAO.findByUsername("emp")).thenReturn(Optional.of(employee));
        }

        @Test
        void employeeFindsCustomerByUsername() {
            assertEquals(alice, service.findCustomer(employee, "alice"));
        }

        @Test
        void usernameIsTrimmed() {
            assertEquals(alice, service.findCustomer(employee, "  alice "));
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
            List<BankAccount> accounts = List.of(
                    new BankAccount(alice, ACCOUNT_ID, "checking", BigDecimal.TEN, BankAccount.Status.ACTIVE));
            when(userDAO.findById(alice.id())).thenReturn(Optional.of(alice));
            when(accountDAO.findByUserId(alice.id())).thenReturn(accounts);
            logsSucceed();

            Result<List<BankAccount>> result = service.getAccountsForCustomer(employee, alice.id());

            assertEquals(accounts, result.value());
            assertTrue(result.warnings().isEmpty());
            ActivityLog log = loggedEntry();
            assertEquals(ActivityLog.ActionType.ACCOUNT_VIEW, log.actionType());
            assertEquals(employee.id(), log.employeeId());
            assertEquals(alice.id(), log.customerId());
            assertNull(log.bankAccountId());
        }

        @Test
        void employeeIdIsNotACustomer() {
            when(userDAO.findById(employee.id())).thenReturn(Optional.of(employee));

            assertThrows(NotFoundException.class, () -> service.getAccountsForCustomer(employee, employee.id()));
            verifyNoInteractions(accountDAO, logDAO);
        }

        @Test
        void unknownCustomerThrowsNotFound() {
            assertThrows(NotFoundException.class, () -> service.getAccountsForCustomer(employee, 404));
        }

        @Test
        void customerCannotUse() {
            assertThrows(AuthException.class, () -> service.getAccountsForCustomer(alice, bob.id()));
            verifyNoInteractions(accountDAO, logDAO);
        }

        @Test
        void logFailureReturnsAccountsWithWarning() {
            when(userDAO.findById(alice.id())).thenReturn(Optional.of(alice));
            when(logDAO.create(any())).thenThrow(new RuntimeException("mongo down"));

            Result<List<BankAccount>> result = service.getAccountsForCustomer(employee, alice.id());

            assertNotNull(result.value());
            assertEquals(List.of(ActivityRecorder.LOG_FAILED), result.warnings());
        }
    }

    @Nested
    class GetAllAccounts {
        @Test
        void employeeSeesAllAccountsAndIsLogged() {
            List<BankAccount> accounts = List.of(
                    new BankAccount(alice, 1, "checking", BigDecimal.TEN, BankAccount.Status.ACTIVE),
                    new BankAccount(bob, 2, "savings", BigDecimal.ZERO, BankAccount.Status.CLOSED));
            when(accountDAO.findAll()).thenReturn(accounts);
            logsSucceed();

            Result<List<BankAccount>> result = service.getAllAccounts(employee);

            assertEquals(accounts, result.value());
            ActivityLog log = loggedEntry();
            assertEquals(ActivityLog.ActionType.ACCOUNT_VIEW, log.actionType());
            assertNull(log.bankAccountId());
            assertNull(log.customerId());
        }

        @Test
        void customerCannotUse() {
            assertThrows(AuthException.class, () -> service.getAllAccounts(alice));
            verifyNoInteractions(accountDAO, logDAO);
        }
    }

    @Nested
    class FreezeAccount {
        @Test
        void employeeFreezesActiveAccountWithNoteAndLog() {
            BankAccount account = stored(alice, BankAccount.Status.ACTIVE, "10");
            logsSucceed();
            notesSucceed();

            Result<BankAccount> result = service.freezeAccount(employee, ACCOUNT_ID,
                    "Possible compromise", List.of("suspicious-activity"));

            assertSame(account, result.value());
            assertEquals(BankAccount.Status.FROZEN, savedStatus());
            assertTrue(result.warnings().isEmpty());

            ActivityLog log = loggedEntry();
            assertEquals(ActivityLog.ActionType.ACCOUNT_FREEZE, log.actionType());
            assertEquals(employee.id(), log.employeeId());
            assertEquals(ACCOUNT_ID, log.bankAccountId());
            assertEquals(alice.id(), log.customerId());

            verify(noteService).createNote(eq(employee), eq(ACCOUNT_ID), eq("Possible compromise"), isNull(),
                    eq(List.of("account-frozen", "suspicious-activity")));
        }

        @Test
        void postgresIsUpdatedBeforeMongoWrites() {
            stored(alice, BankAccount.Status.ACTIVE, "10");
            logsSucceed();
            notesSucceed();

            service.freezeAccount(employee, ACCOUNT_ID, "Reason", null);

            InOrder order = inOrder(accountDAO, logDAO, noteService);
            order.verify(accountDAO).update(any());
            order.verify(logDAO).create(any());
            order.verify(noteService).createNote(any(), anyLong(), any(), any(), any());
        }

        @Test
        void nullTagsStillAddsStatusTag() {
            stored(alice, BankAccount.Status.ACTIVE, "10");
            logsSucceed();
            notesSucceed();

            service.freezeAccount(employee, ACCOUNT_ID, "Reason", null);

            verify(noteService).createNote(any(), anyLong(), any(), any(), eq(List.of("account-frozen")));
        }

        @Test
        void noteIsRequired() {
            assertThrows(ValidationException.class, () -> service.freezeAccount(employee, ACCOUNT_ID, " ", null));
            assertThrows(ValidationException.class, () -> service.freezeAccount(employee, ACCOUNT_ID, null, null));
            verifyNoInteractions(accountDAO, logDAO, noteService);
        }

        @Test
        void alreadyFrozenIsRejected() {
            stored(alice, BankAccount.Status.FROZEN, "10");

            assertThrows(InvalidOperationException.class,
                    () -> service.freezeAccount(employee, ACCOUNT_ID, "Reason", null));
            verify(accountDAO, never()).update(any());
        }

        @Test
        void closedAccountCannotBeFrozen() {
            stored(alice, BankAccount.Status.CLOSED, "0");

            assertThrows(InvalidOperationException.class,
                    () -> service.freezeAccount(employee, ACCOUNT_ID, "Reason", null));
            verify(accountDAO, never()).update(any());
        }

        @Test
        void customerCannotFreezeEvenOwnAccount() {
            assertThrows(AuthException.class, () -> service.freezeAccount(alice, ACCOUNT_ID, "Reason", null));
            verifyNoInteractions(accountDAO, logDAO, noteService);
        }

        @Test
        void missingAccountThrowsNotFound() {
            assertThrows(NotFoundException.class, () -> service.freezeAccount(employee, ACCOUNT_ID, "Reason", null));
            verifyNoInteractions(logDAO, noteService);
        }

        @Test
        void logFailureKeepsFreezeAndWarns() {
            stored(alice, BankAccount.Status.ACTIVE, "10");
            when(logDAO.create(any())).thenThrow(new RuntimeException("mongo down"));
            notesSucceed();

            Result<BankAccount> result = service.freezeAccount(employee, ACCOUNT_ID, "Reason", null);

            assertEquals(BankAccount.Status.FROZEN, savedStatus());
            assertEquals(List.of(ActivityRecorder.LOG_FAILED), result.warnings());
        }

        @Test
        void noteFailureKeepsFreezeAndAsksForReentry() {
            stored(alice, BankAccount.Status.ACTIVE, "10");
            logsSucceed();
            when(noteService.createNote(any(), anyLong(), any(), any(), any()))
                    .thenThrow(new DataAccessException("mongo down"));

            Result<BankAccount> result = service.freezeAccount(employee, ACCOUNT_ID, "Reason", null);

            assertEquals(BankAccount.Status.FROZEN, savedStatus());
            assertEquals(1, result.warnings().size());
            assertTrue(result.warnings().get(0).contains(NOTE_FAILED));
        }

        @Test
        void noteServiceWarningsArePassedThrough() {
            stored(alice, BankAccount.Status.ACTIVE, "10");
            logsSucceed();
            when(noteService.createNote(any(), anyLong(), any(), any(), any()))
                    .thenReturn(new Result<>(null, List.of(ActivityRecorder.LOG_FAILED)));

            Result<BankAccount> result = service.freezeAccount(employee, ACCOUNT_ID, "Reason", null);

            assertEquals(List.of(ActivityRecorder.LOG_FAILED), result.warnings());
        }

        @Test
        void logAndNoteFailuresBothWarn() {
            stored(alice, BankAccount.Status.ACTIVE, "10");
            when(logDAO.create(any())).thenReturn(false);
            when(noteService.createNote(any(), anyLong(), any(), any(), any()))
                    .thenThrow(new RuntimeException("mongo down"));

            Result<BankAccount> result = service.freezeAccount(employee, ACCOUNT_ID, "Reason", null);

            assertEquals(BankAccount.Status.FROZEN, savedStatus());
            assertEquals(2, result.warnings().size());
        }
    }

    @Nested
    class UnfreezeAccount {
        @Test
        void employeeUnfreezesWithNoteAndLog() {
            stored(alice, BankAccount.Status.FROZEN, "10");
            logsSucceed();
            notesSucceed();

            Result<BankAccount> result = service.unfreezeAccount(employee, ACCOUNT_ID,
                    "Review complete, no fraud", List.of("resolved"));

            assertEquals(BankAccount.Status.ACTIVE, savedStatus());
            assertTrue(result.warnings().isEmpty());
            assertEquals(ActivityLog.ActionType.ACCOUNT_UNFREEZE, loggedEntry().actionType());
            verify(noteService).createNote(eq(employee), eq(ACCOUNT_ID), eq("Review complete, no fraud"), isNull(),
                    eq(List.of("account-unfrozen", "resolved")));
        }

        @Test
        void noteIsRequired() {
            assertThrows(ValidationException.class, () -> service.unfreezeAccount(employee, ACCOUNT_ID, "", null));
            assertThrows(ValidationException.class, () -> service.unfreezeAccount(employee, ACCOUNT_ID, null, null));
            verifyNoInteractions(accountDAO, logDAO, noteService);
        }

        @Test
        void activeAccountCannotBeUnfrozen() {
            stored(alice, BankAccount.Status.ACTIVE, "10");

            assertThrows(InvalidOperationException.class,
                    () -> service.unfreezeAccount(employee, ACCOUNT_ID, "Outcome", null));
            verify(accountDAO, never()).update(any());
        }

        @Test
        void closedAccountCannotBeUnfrozen() {
            stored(alice, BankAccount.Status.CLOSED, "0");

            assertThrows(InvalidOperationException.class,
                    () -> service.unfreezeAccount(employee, ACCOUNT_ID, "Outcome", null));
            verify(accountDAO, never()).update(any());
        }

        @Test
        void customerCannotUnfreeze() {
            assertThrows(AuthException.class, () -> service.unfreezeAccount(alice, ACCOUNT_ID, "Outcome", null));
            verifyNoInteractions(accountDAO, logDAO, noteService);
        }

        @Test
        void noteFailureKeepsUnfreezeAndWarns() {
            stored(alice, BankAccount.Status.FROZEN, "10");
            logsSucceed();
            when(noteService.createNote(any(), anyLong(), any(), any(), any()))
                    .thenThrow(new RuntimeException("mongo down"));

            Result<BankAccount> result = service.unfreezeAccount(employee, ACCOUNT_ID, "Outcome", null);

            assertEquals(BankAccount.Status.ACTIVE, savedStatus());
            assertEquals(1, result.warnings().size());
            assertTrue(result.warnings().get(0).contains(NOTE_FAILED));
        }
    }

    @Nested
    class CloseAccount {
        @Test
        void ownerClosesEmptyAccount() {
            BankAccount account = stored(alice, BankAccount.Status.ACTIVE, "0.00");

            BankAccount closed = service.closeAccount(alice, ACCOUNT_ID);

            assertSame(account, closed);
            assertEquals(BankAccount.Status.CLOSED, savedStatus());
        }

        @Test
        void accountWithBalanceCannotBeClosed() {
            stored(alice, BankAccount.Status.ACTIVE, "0.01");

            assertThrows(InvalidOperationException.class, () -> service.closeAccount(alice, ACCOUNT_ID));
            verify(accountDAO, never()).update(any());
        }

        @Test
        void alreadyClosedIsRejected() {
            stored(alice, BankAccount.Status.CLOSED, "0");

            assertThrows(InvalidOperationException.class, () -> service.closeAccount(alice, ACCOUNT_ID));
            verify(accountDAO, never()).update(any());
        }

        @Test
        void customerCannotCloseFrozenAccount() {
            stored(alice, BankAccount.Status.FROZEN, "0");

            InvalidOperationException e = assertThrows(InvalidOperationException.class,
                    () -> service.closeAccount(alice, ACCOUNT_ID));
            assertTrue(e.getMessage().contains("contact the bank"));
            verify(accountDAO, never()).update(any());
        }

        @Test
        void employeeCanCloseFrozenEmptyAccount() {
            stored(alice, BankAccount.Status.FROZEN, "0");

            service.closeAccount(employee, ACCOUNT_ID);

            assertEquals(BankAccount.Status.CLOSED, savedStatus());
        }

        @Test
        void otherCustomerCannotClose() {
            stored(alice, BankAccount.Status.ACTIVE, "0");

            assertThrows(AuthException.class, () -> service.closeAccount(bob, ACCOUNT_ID));
            verify(accountDAO, never()).update(any());
        }

        @Test
        void missingAccountThrowsNotFound() {
            assertThrows(NotFoundException.class, () -> service.closeAccount(alice, ACCOUNT_ID));
        }
    }
}
