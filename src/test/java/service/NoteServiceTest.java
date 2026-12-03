package service;

import dao.AccountNoteDAO;
import dao.ActivityLogDAO;
import dao.BankAccountDAO;
import dao.TransactionDAO;
import dao.UserDAO;
import exception.AuthException;
import exception.DataAccessException;
import exception.NotFoundException;
import exception.ValidationException;
import model.AccountNote;
import model.ActivityLog;
import model.BankAccount;
import model.NoteThread;
import model.Transaction;
import model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NoteServiceTest {

    private static final long ACCOUNT_ID = 100;
    private static final Instant T0 = Instant.parse("2026-01-01T00:00:00Z");

    @Mock private AccountNoteDAO noteDAO;
    @Mock private ActivityLogDAO logDAO;
    @Mock private TransactionDAO transactionDAO;
    @Mock private BankAccountDAO accountDAO;
    @Mock private UserDAO userDAO;

    private NoteService service;
    private User employee;
    private User customer;
    private BankAccount account;

    @BeforeEach
    void setUp() {
        employee = new User(1, new User.Name("Erin", "Employee"), new User.Credentials("emp", "hash"), User.Type.EMPLOYEE);
        customer = new User(2, new User.Name("Cal", "Customer"), new User.Credentials("cust", "hash"), User.Type.CUSTOMER);
        account = new BankAccount(customer, ACCOUNT_ID, "checking", BigDecimal.TEN, BankAccount.Status.ACTIVE);

        // real AuthService so role checks run as they do in the app; lenient since not every test logs in
        lenient().when(userDAO.findById(employee.id())).thenReturn(Optional.of(employee));
        lenient().when(userDAO.findById(customer.id())).thenReturn(Optional.of(customer));

        service = new NoteService(noteDAO, logDAO, transactionDAO, accountDAO, new AuthService(userDAO));
    }

    // a note on ACCOUNT_ID written `minutes` after T0
    private static AccountNote note(String id, int minutes, String correctsNoteId, String... tags) {
        return new AccountNote(id, ACCOUNT_ID, 1, "text " + id, T0.plusSeconds(minutes * 60L), null,
                Arrays.asList(tags), correctsNoteId);
    }

    private static List<String> ids(List<AccountNote> notes) {
        return notes.stream().map(AccountNote::id).toList();
    }

    private void accountExists() {
        when(accountDAO.findById(ACCOUNT_ID)).thenReturn(Optional.of(account));
    }

    private void writesSucceed() {
        when(noteDAO.create(any())).thenReturn(true);
        when(logDAO.create(any())).thenReturn(true);
    }

    private AccountNote savedNote() {
        ArgumentCaptor<AccountNote> captor = ArgumentCaptor.forClass(AccountNote.class);
        verify(noteDAO).create(captor.capture());
        return captor.getValue();
    }


    @Nested
    class NormalizeTags {
        @Test
        void trimsLowercasesAndHyphenates() {
            assertEquals(List.of("customer-request"), NoteService.normalizeTags(List.of(" Customer Request ")));
            assertEquals(List.of("wire-transfer"), NoteService.normalizeTags(List.of("WIRE__transfer")));
            assertEquals(List.of("fraud-review"), NoteService.normalizeTags(List.of("-fraud -  review-")));
        }

        @Test
        void removesDuplicatesKeepingFirstOrder() {
            assertEquals(List.of("wire-transfer", "customer-request"),
                    NoteService.normalizeTags(List.of("wire-transfer", "Customer Request", "Wire Transfer", "customer_request")));
        }

        @Test
        void rejectsBlankTags() {
            assertThrows(ValidationException.class, () -> NoteService.normalizeTags(List.of("general", "   ")));
            assertThrows(ValidationException.class, () -> NoteService.normalizeTags(List.of(" - _ ")));
            assertThrows(ValidationException.class, () -> NoteService.normalizeTags(Arrays.asList("general", null)));
        }

        @Test
        void rejectsMissingTags() {
            assertThrows(ValidationException.class, () -> NoteService.normalizeTags(List.of()));
            assertThrows(ValidationException.class, () -> NoteService.normalizeTags(null));
        }
    }


    @Nested
    class CreateNote {
        @Test
        void savesNormalizedNoteAndLogsIt() {
            accountExists();
            writesSucceed();

            Result<AccountNote> result = service.createNote(employee, ACCOUNT_ID, "  Called customer  ", null,
                    List.of(" Customer Contact", "general", "GENERAL"));

            AccountNote saved = savedNote();
            assertSame(saved, result.value());
            assertTrue(result.warnings().isEmpty());
            assertEquals(ACCOUNT_ID, saved.bankAccountId());
            assertEquals(employee.id(), saved.authorId());
            assertEquals("Called customer", saved.note());
            assertEquals(List.of("customer-contact", "general"), saved.tags());
            assertNull(saved.correctsNoteId());

            ArgumentCaptor<ActivityLog> log = ArgumentCaptor.forClass(ActivityLog.class);
            verify(logDAO).create(log.capture());
            assertEquals(ActivityLog.ActionType.NOTE_CREATE, log.getValue().actionType());
            assertEquals(employee.id(), log.getValue().employeeId());
            assertEquals(ACCOUNT_ID, log.getValue().bankAccountId());
            assertEquals(customer.id(), log.getValue().customerId());
        }

        @Test
        void linksTransactionOnSameAccount() {
            accountExists();
            writesSucceed();
            when(transactionDAO.findById(55)).thenReturn(Optional.of(
                    new Transaction(55, ACCOUNT_ID, BigDecimal.ONE, T0, Transaction.Type.WITHDRAW, BigDecimal.TEN)));

            service.createNote(employee, ACCOUNT_ID, "Odd withdrawal", 55L, List.of("suspicious-activity"));

            assertEquals(55L, savedNote().transactionId());
        }

        @Test
        void rejectsTransactionFromAnotherAccount() {
            accountExists();
            when(transactionDAO.findById(55)).thenReturn(Optional.of(
                    new Transaction(55, 999, BigDecimal.ONE, T0, Transaction.Type.WITHDRAW, BigDecimal.TEN)));

            assertThrows(ValidationException.class,
                    () -> service.createNote(employee, ACCOUNT_ID, "text", 55L, List.of("general")));
            verify(noteDAO, never()).create(any());
        }

        @Test
        void rejectsUnknownTransaction() {
            accountExists();
            when(transactionDAO.findById(55)).thenReturn(Optional.empty());

            assertThrows(NotFoundException.class,
                    () -> service.createNote(employee, ACCOUNT_ID, "text", 55L, List.of("general")));
            verify(noteDAO, never()).create(any());
        }

        @Test
        void rejectsUnknownAccount() {
            when(accountDAO.findById(ACCOUNT_ID)).thenReturn(Optional.empty());

            assertThrows(NotFoundException.class,
                    () -> service.createNote(employee, ACCOUNT_ID, "text", null, List.of("general")));
            verifyNoInteractions(noteDAO, logDAO);
        }

        @Test
        void rejectsBlankTextOrTags() {
            accountExists();

            assertThrows(ValidationException.class,
                    () -> service.createNote(employee, ACCOUNT_ID, "  ", null, List.of("general")));
            assertThrows(ValidationException.class,
                    () -> service.createNote(employee, ACCOUNT_ID, "text", null, List.of(" ")));
            assertThrows(ValidationException.class,
                    () -> service.createNote(employee, ACCOUNT_ID, "text", null, List.of()));
            verifyNoInteractions(noteDAO, logDAO);
        }

        @Test
        void customersAndAnonymousUsersAreRejected() {
            assertThrows(AuthException.class,
                    () -> service.createNote(customer, ACCOUNT_ID, "text", null, List.of("general")));
            assertThrows(AuthException.class,
                    () -> service.createNote(null, ACCOUNT_ID, "text", null, List.of("general")));
            verifyNoInteractions(noteDAO, logDAO, accountDAO);
        }

        @Test
        void failedNoteWriteThrowsAndIsNotLogged() {
            accountExists();
            when(noteDAO.create(any())).thenReturn(false);

            assertThrows(DataAccessException.class,
                    () -> service.createNote(employee, ACCOUNT_ID, "text", null, List.of("general")));
            verifyNoInteractions(logDAO);
        }

        @Test
        void mongoExceptionOnNoteWriteBecomesDataAccessException() {
            accountExists();
            when(noteDAO.create(any())).thenThrow(new RuntimeException("mongo down"));

            assertThrows(DataAccessException.class,
                    () -> service.createNote(employee, ACCOUNT_ID, "text", null, List.of("general")));
        }

        @Test
        void failedLogWriteKeepsNoteAndWarns() {
            accountExists();
            when(noteDAO.create(any())).thenReturn(true);
            when(logDAO.create(any())).thenThrow(new DataAccessException("mongo down"));

            Result<AccountNote> result = service.createNote(employee, ACCOUNT_ID, "text", null, List.of("general"));

            assertNotNull(result.value());
            assertEquals(List.of(ActivityRecorder.LOG_FAILED), result.warnings());
        }
    }


    @Nested
    class CorrectNote {
        private final AccountNote original = new AccountNote("orig", ACCOUNT_ID, 7, "Wrong amount noted", T0, 55L,
                List.of("suspicious-activity"));

        @Test
        void savesNewNoteLinkedToOriginal() {
            when(noteDAO.findById("orig")).thenReturn(Optional.of(original));
            accountExists();
            writesSucceed();

            Result<AccountNote> result = service.correctNote(employee, " orig ", "Amount was $500", null);

            AccountNote correction = savedNote();
            assertSame(correction, result.value());
            assertNotEquals("orig", correction.id());
            assertEquals("orig", correction.correctsNoteId());
            assertEquals(ACCOUNT_ID, correction.bankAccountId());
            assertEquals(55L, correction.transactionId());
            assertEquals(employee.id(), correction.authorId());
            assertEquals("Amount was $500", correction.note());
            assertEquals(List.of("suspicious-activity"), correction.tags()); // inherited when none given
            verify(logDAO).create(argThat(l -> l.actionType() == ActivityLog.ActionType.NOTE_CREATE));
        }

        @Test
        void normalizesReplacementTags() {
            when(noteDAO.findById("orig")).thenReturn(Optional.of(original));
            accountExists();
            writesSucceed();

            service.correctNote(employee, "orig", "Cleared after review", List.of(" Resolved "));

            assertEquals(List.of("resolved"), savedNote().tags());
        }

        @Test
        void unknownOriginalIsRejected() {
            when(noteDAO.findById("nope")).thenReturn(Optional.empty());

            assertThrows(NotFoundException.class, () -> service.correctNote(employee, "nope", "text", null));
            verify(noteDAO, never()).create(any());
        }

        @Test
        void blankIdIsRejected() {
            assertThrows(ValidationException.class, () -> service.correctNote(employee, " ", "text", null));
            assertThrows(ValidationException.class, () -> service.correctNote(employee, null, "text", null));
            verifyNoInteractions(noteDAO);
        }

        @Test
        void customersAreRejected() {
            assertThrows(AuthException.class, () -> service.correctNote(customer, "orig", "text", null));
            verifyNoInteractions(noteDAO);
        }
    }


    @Nested
    class NoteThreads {
        @Test
        void groupsCorrectionsUnderTheirOriginal() {
            accountExists();
            // A <- C <- D is a chain of corrections; E corrects a note that no longer exists
            AccountNote a = note("A", 0, null, "general");
            AccountNote b = note("B", 10, null, "general");
            AccountNote c = note("C", 5, "A", "general");
            AccountNote d = note("D", 20, "C", "general");
            AccountNote e = note("E", 15, "ghost", "general");
            when(noteDAO.filter(ACCOUNT_ID)).thenReturn(List.of(d, e, b, c, a));

            List<NoteThread> threads = service.getNoteThreads(employee, ACCOUNT_ID);

            assertEquals(List.of("E", "B", "A"), threads.stream().map(t -> t.original().id()).toList());
            NoteThread threadA = threads.get(2);
            assertEquals(List.of("C", "D"), ids(threadA.corrections()));
            assertTrue(threadA.isCorrected());
            assertSame(d, threadA.latest());
            assertFalse(threads.get(1).isCorrected());
            assertSame(b, threads.get(1).latest());
        }

        @Test
        void threadCanBeLoadedFromAnyNoteInIt() {
            AccountNote a = note("A", 0, null, "general");
            AccountNote c = note("C", 5, "A", "general");
            AccountNote d = note("D", 20, "C", "general");
            when(noteDAO.findById("D")).thenReturn(Optional.of(d));
            when(noteDAO.findById("C")).thenReturn(Optional.of(c));
            when(noteDAO.findById("A")).thenReturn(Optional.of(a));
            when(noteDAO.findCorrections("A")).thenReturn(List.of(c));
            when(noteDAO.findCorrections("C")).thenReturn(List.of(d));
            when(noteDAO.findCorrections("D")).thenReturn(List.of());

            NoteThread thread = service.getNoteThread(employee, "D");

            assertSame(a, thread.original());
            assertEquals(List.of("C", "D"), ids(thread.corrections()));
        }

        @Test
        void unknownNoteIsRejected() {
            when(noteDAO.findById("nope")).thenReturn(Optional.empty());
            assertThrows(NotFoundException.class, () -> service.getNoteThread(employee, "nope"));
        }

        @Test
        void customersCannotReadNotes() {
            assertThrows(AuthException.class, () -> service.getNoteThreads(customer, ACCOUNT_ID));
            assertThrows(AuthException.class, () -> service.getNoteThread(customer, "A"));
            assertThrows(AuthException.class, () -> service.getAllNotes(customer, ACCOUNT_ID));
            verifyNoInteractions(noteDAO);
        }
    }


    @Nested
    class Searching {
        @Test
        void searchNormalizesTagsAcrossAllAccounts() {
            AccountNote hit = note("A", 0, null, "fraud-review");
            when(noteDAO.filter(true, "fraud-review", "customer-request")).thenReturn(List.of(hit));

            List<AccountNote> result = service.searchByTags(employee, true, List.of(" Fraud Review", "customer_request"));

            assertEquals(List.of(hit), result);
        }

        @Test
        void searchOnOneAccount() {
            accountExists();
            when(noteDAO.filter(ACCOUNT_ID, false, "suspicious-activity")).thenReturn(List.of());

            assertTrue(service.searchByTags(employee, false, List.of("Suspicious Activity"), ACCOUNT_ID).isEmpty());
            verify(noteDAO).filter(ACCOUNT_ID, false, "suspicious-activity");
        }

        @Test
        void searchNeedsAtLeastOneTag() {
            assertThrows(ValidationException.class, () -> service.searchByTags(employee, false, List.of()));
            assertThrows(ValidationException.class, () -> service.searchByTags(employee, false, null));
            verifyNoInteractions(noteDAO);
        }

        @Test
        void searchOnUnknownAccountIsRejected() {
            when(accountDAO.findById(ACCOUNT_ID)).thenReturn(Optional.empty());
            assertThrows(NotFoundException.class,
                    () -> service.searchByTags(employee, false, List.of("general"), ACCOUNT_ID));
        }

        @Test
        void searchByAuthorDelegates() {
            when(noteDAO.filterByAuthor(7)).thenReturn(List.of());
            assertTrue(service.searchByAuthor(employee, 7).isEmpty());
        }

        @Test
        void timeRangeMustBeOrderedAndComplete() {
            assertThrows(ValidationException.class,
                    () -> service.searchByTimeRange(employee, ACCOUNT_ID, T0.plusSeconds(60), T0));
            assertThrows(ValidationException.class,
                    () -> service.searchByTimeRange(employee, ACCOUNT_ID, null, T0));
            verifyNoInteractions(noteDAO);
        }

        @Test
        void timeRangeDelegates() {
            accountExists();
            Instant end = T0.plusSeconds(3600);
            when(noteDAO.filter(ACCOUNT_ID, T0, end)).thenReturn(List.of());

            assertTrue(service.searchByTimeRange(employee, ACCOUNT_ID, T0, end).isEmpty());
        }

        @Test
        void customersCannotSearch() {
            assertThrows(AuthException.class, () -> service.searchByTags(customer, false, List.of("general")));
            assertThrows(AuthException.class, () -> service.searchByAuthor(customer, 1));
            verifyNoInteractions(noteDAO);
        }
    }


    @Nested
    class Tags {
        @Test
        void tagsInUseAreSorted() {
            when(noteDAO.findDistinctTags()).thenReturn(List.of("wire-transfer", "general"));
            assertEquals(List.of("general", "wire-transfer"), service.getTagsInUse(employee));
        }

        @Test
        void suggestionsAreStarterTagsThenOtherTagsInUse() {
            when(noteDAO.findDistinctTags()).thenReturn(List.of("vip-customer", "general"));

            List<String> suggested = service.getSuggestedTags(employee);

            assertEquals(NoteService.SUGGESTED_TAGS, suggested.subList(0, NoteService.SUGGESTED_TAGS.size()));
            assertEquals(List.of("vip-customer"), suggested.subList(NoteService.SUGGESTED_TAGS.size(), suggested.size()));
        }

        @Test
        void suggestionsFallBackToStarterTagsWhenMongoFails() {
            when(noteDAO.findDistinctTags()).thenThrow(new DataAccessException("mongo down"));
            assertEquals(NoteService.SUGGESTED_TAGS, service.getSuggestedTags(employee));
        }
    }


    @Nested
    class OpenSuspiciousFlags {
        @Test
        void onlyAccountsWithoutLaterResolutionAreOpen() {
            List<AccountNote> notes = List.of(
                    // account 10: flagged then resolved -> closed
                    new AccountNote("a", 10, 1, "x", T0, null, List.of("suspicious-activity")),
                    new AccountNote("b", 10, 1, "x", T0.plusSeconds(10), null, List.of("resolved")),
                    // account 20: flagged, never resolved -> open
                    new AccountNote("c", 20, 1, "x", T0.plusSeconds(5), null, List.of("suspicious-activity")),
                    // account 30: resolved, then flagged again -> open, latest flag returned
                    new AccountNote("d", 30, 1, "x", T0, null, List.of("suspicious-activity")),
                    new AccountNote("e", 30, 1, "x", T0.plusSeconds(1), null, List.of("resolved")),
                    new AccountNote("f", 30, 1, "x", T0.plusSeconds(20), null, List.of("suspicious-activity")),
                    // account 40: one note tagged both -> counts as resolved
                    new AccountNote("g", 40, 1, "x", T0, null, List.of("suspicious-activity", "resolved")));
            when(noteDAO.filter(false, NoteService.SUSPICIOUS_TAG, NoteService.RESOLVED_TAG)).thenReturn(notes);

            assertEquals(List.of("f", "c"), ids(service.getOpenSuspiciousFlags(employee)));
        }

        @Test
        void customersAreRejected() {
            assertThrows(AuthException.class, () -> service.getOpenSuspiciousFlags(customer));
            verifyNoInteractions(noteDAO);
        }
    }


    @Nested
    class ActivityLogs {
        @Test
        void activityForAccountChecksAccountThenDelegates() {
            accountExists();
            when(logDAO.filterByBankAccount(ACCOUNT_ID)).thenReturn(List.of());

            assertTrue(service.getActivityForAccount(employee, ACCOUNT_ID).isEmpty());
        }

        @Test
        void activityForUnknownAccountIsRejected() {
            when(accountDAO.findById(ACCOUNT_ID)).thenReturn(Optional.empty());
            assertThrows(NotFoundException.class, () -> service.getActivityForAccount(employee, ACCOUNT_ID));
            verifyNoInteractions(logDAO);
        }

        @Test
        void filtersAreValidated() {
            assertThrows(ValidationException.class,
                    () -> service.getActivity(employee, (ActivityLog.ActionType) null));
            assertThrows(ValidationException.class,
                    () -> service.getActivity(employee, T0.plusSeconds(1), T0));
            verifyNoInteractions(logDAO);
        }

        @Test
        void filtersDelegate() {
            Instant end = T0.plusSeconds(60);
            when(logDAO.filterByEmployee(1)).thenReturn(List.of());
            when(logDAO.filter(ActivityLog.ActionType.WIRE_TRANSFER)).thenReturn(List.of());
            when(logDAO.filter(T0, end)).thenReturn(List.of());

            service.getActivityByEmployee(employee, 1);
            service.getActivity(employee, ActivityLog.ActionType.WIRE_TRANSFER);
            service.getActivity(employee, T0, end);

            verify(logDAO).filterByEmployee(1);
            verify(logDAO).filter(ActivityLog.ActionType.WIRE_TRANSFER);
            verify(logDAO).filter(T0, end);
        }

        @Test
        void customersCannotViewActivity() {
            assertThrows(AuthException.class, () -> service.getActivityForAccount(customer, ACCOUNT_ID));
            assertThrows(AuthException.class, () -> service.getActivityByEmployee(customer, 1));
            assertThrows(AuthException.class,
                    () -> service.getActivity(customer, ActivityLog.ActionType.ACCOUNT_VIEW));
            verifyNoInteractions(logDAO);
        }
    }
}
