package service;

import dao.AccountNoteDAO;
import dao.ActivityLogDAO;
import dao.TransactionDAO;
import model.AccountNote;
import model.ActivityLog;
import model.User;

import java.time.Instant;
import java.util.List;

/**
 * For employees to create, find and manage notes about accounts
 */
public class NoteService {

    private final AccountNoteDAO accountNoteDAO;
    private final ActivityLogDAO activityLogDAO;
    private final TransactionDAO transactionDAO;
    private final AuthService authService;
    private final AccountService accountService;

    public NoteService(AccountNoteDAO anDAO, ActivityLogDAO alDAO, TransactionDAO tDAO,
                       AuthService authService, AccountService accountService) {
        this.accountNoteDAO = anDAO;
        this.activityLogDAO = alDAO;
        this.transactionDAO = tDAO;
        this.authService = authService;
        this.accountService = accountService;
    }

    public AccountNote createNote(User employee, long accountId, String text, Long transactionId, List<String> tags) {
        throw new UnsupportedOperationException();
    }

    public List<AccountNote> getNotes(User employee, long accountId) {
        throw new UnsupportedOperationException();
    }

    public List<AccountNote> searchByTags(User employee, boolean matchAllTags, List<String> tags) {
        throw new UnsupportedOperationException();
    }

    public List<AccountNote> searchByTags(User employee, long accountId, boolean matchAllTags, List<String> tags) {
        throw new UnsupportedOperationException();
    }

    public List<AccountNote> getNotesSince(User employee, Instant since) {
        throw new UnsupportedOperationException();
    }

    public AccountNote updateNote(User employee, AccountNote note, String newText, List<String> newTags) {
        throw new UnsupportedOperationException();
    }

    public void deleteNote(User employee, AccountNote note) {
        throw new UnsupportedOperationException();
    }

    public List<ActivityLog> getActivityForAccount(User employee, long accountId) {
        throw new UnsupportedOperationException();
    }

    public List<ActivityLog> getActivityByEmployee(User employee, long employeeId) {
        throw new UnsupportedOperationException();
    }

    public List<ActivityLog> getActivity(User employee, ActivityLog.ActionType actionType) {
        throw new UnsupportedOperationException();
    }

    public List<ActivityLog> getActivity(User employee, Instant start, Instant end) {
        throw new UnsupportedOperationException();
    }
}
