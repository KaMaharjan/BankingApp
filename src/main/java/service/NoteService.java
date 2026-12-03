package service;

import dao.AccountNoteDAO;
import dao.ActivityLogDAO;
import dao.BankAccountDAO;
import dao.TransactionDAO;
import exception.DataAccessException;
import exception.NotFoundException;
import exception.ValidationException;
import model.AccountNote;
import model.ActivityLog;
import model.BankAccount;
import model.NoteThread;
import model.User;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * For employees to create, find and manage notes about accounts, and to read the activity log.
 * Notes are append-only (US-38): mistakes are fixed with {@link #correctNote}, never by editing or deleting.
 * Every method is employee-only (US-39).
 */
public class NoteService {

    public static final String SUSPICIOUS_TAG = "suspicious-activity";
    public static final String RESOLVED_TAG = "resolved";

    /** Starter tags suggested to employees when writing a note (US-35). */
    public static final List<String> SUGGESTED_TAGS = List.of(
            "general", SUSPICIOUS_TAG, "customer-request", "wire-transfer", "identity-verified",
            "fraud-review", "account-frozen", "account-unfrozen", "large-deposit", "large-withdrawal",
            "customer-contact", "address-change", "complaint", "follow-up-required", RESOLVED_TAG
    );

    private final AccountNoteDAO accountNoteDAO;
    private final TransactionDAO transactionDAO;
    private final BankAccountDAO bankAccountDAO;
    private final AuthService authService;
    private final ActivityRecorder activity;
    private final ActivityLogDAO activityLogDAO;

    public NoteService(AccountNoteDAO anDAO, ActivityLogDAO alDAO, TransactionDAO tDAO, BankAccountDAO baDAO,
                       AuthService authService) {
        this.accountNoteDAO = anDAO;
        this.activityLogDAO = alDAO;
        this.transactionDAO = tDAO;
        this.bankAccountDAO = baDAO;
        this.authService = authService;
        this.activity = new ActivityRecorder(alDAO);
    }


    // writing notes //

    public Result<AccountNote> createNote(User employee, long accountId, String text, Long transactionId,
                                          List<String> tags) {
        User verified = authService.requireEmployee(employee);

        BankAccount account = requireAccount(accountId);
        if (transactionId != null)
            requireTransactionOnAccount(transactionId, accountId);

        AccountNote note = new AccountNote(null, accountId, verified.id(), requireText(text), Instant.now(),
                transactionId, normalizeTags(tags));
        return save(verified, account, note, "Created note " + note.id() + " " + note.tags());
    }

    /** Add a correction note tied to the original */
    public Result<AccountNote> correctNote(User employee, String originalNoteId, String text, List<String> tags) {
        User verified = authService.requireEmployee(employee);

        AccountNote original = requireNote(originalNoteId);
        BankAccount account = requireAccount(original.bankAccountId());

        List<String> newTags = (tags == null || tags.isEmpty()) ? original.tags() : normalizeTags(tags);
        AccountNote correction = new AccountNote(null, original.bankAccountId(), verified.id(), requireText(text),
                Instant.now(), original.transactionId(), newTags, original.id());
        return save(verified, account, correction,
                "Created note " + correction.id() + " correcting note " + original.id() + " " + newTags);
    }


    // reading notes //

    public List<AccountNote> getAllNotes(User employee, long accountId) {
        authService.requireEmployee(employee);

        requireAccount(accountId);
        return accountNoteDAO.filter(accountId);
    }

    /**
     * Groups each original note with its corrections attached (oldest correction first), so a correction is never
     * shown apart from what it corrects. Threads are ordered by the original note, newest first.
     */
    public List<NoteThread> getNoteThreads(User employee, long accountId) {
        authService.requireEmployee(employee);
        requireAccount(accountId);

        List<AccountNote> notes = accountNoteDAO.filter(accountId);
        Map<String, AccountNote> byId = new HashMap<>();
        notes.forEach(n -> byId.put(n.id(), n));

        List<AccountNote> originals = new ArrayList<>();
        Map<String, List<AccountNote>> correctionsByOriginal = new HashMap<>();
        for (AccountNote note : notes) {
            AccountNote original = originalOf(note, byId);
            if (original == note)
                originals.add(note);
            else
                correctionsByOriginal.computeIfAbsent(original.id(), k -> new ArrayList<>()).add(note);
        }

        return originals.stream()
                .sorted(Comparator.comparing(AccountNote::timestamp).reversed())
                .map(o -> new NoteThread(o, oldestFirst(correctionsByOriginal.getOrDefault(o.id(), List.of()))))
                .toList();
    }

    /**
     * The full thread containing any note, whether it is an original or a correction.
     * Use this for notes found by a search, which come back as a flat list.
     */
    public NoteThread getNoteThread(User employee, String noteId) {
        authService.requireEmployee(employee);

        // walk up to the original
        AccountNote original = requireNote(noteId);
        Set<String> seen = new HashSet<>();
        while (original.correctsNoteId() != null && seen.add(original.id())) {
            Optional<AccountNote> parent = accountNoteDAO.findById(original.correctsNoteId());
            if (parent.isEmpty())
                break; // the corrected note is missing, so treat this note as the start of the thread
            original = parent.get();
        }

        // then collect every correction below it, including corrections of corrections
        List<AccountNote> corrections = new ArrayList<>();
        Set<String> visited = new HashSet<>(Set.of(original.id()));
        Deque<String> queue = new ArrayDeque<>(List.of(original.id()));
        while (!queue.isEmpty()) {
            for (AccountNote correction : accountNoteDAO.findCorrections(queue.poll())) {
                if (visited.add(correction.id())) {
                    corrections.add(correction);
                    queue.add(correction.id());
                }
            }
        }
        return new NoteThread(original, oldestFirst(corrections));
    }

    public List<AccountNote> searchByTags(User employee, boolean matchAllTags, List<String> tags) {
        authService.requireEmployee(employee);
        return accountNoteDAO.filter(matchAllTags, searchTags(tags));
    }

    public List<AccountNote> searchByTags(User employee, boolean matchAllTags, List<String> tags, long accountId) {
        authService.requireEmployee(employee);
        String[] normalized = searchTags(tags);
        requireAccount(accountId);
        return accountNoteDAO.filter(accountId, matchAllTags, normalized);
    }

    public List<AccountNote> searchByAuthor(User employee, long authorId) {
        authService.requireEmployee(employee);
        return accountNoteDAO.filterByAuthor(authorId);
    }

    public List<AccountNote> searchByTimeRange(User employee, long accountId, Instant start, Instant end) {
        authService.requireEmployee(employee);
        requireRange(start, end);
        requireAccount(accountId);
        return accountNoteDAO.filter(accountId, start, end);
    }


    // tags //

    public List<String> getTagsInUse(User employee) {
        authService.requireEmployee(employee);
        return accountNoteDAO.findDistinctTags().stream().sorted().toList();
    }

    public List<String> getSuggestedTags(User employee) {
        authService.requireEmployee(employee);

        Set<String> tags = new LinkedHashSet<>(SUGGESTED_TAGS);
        try {
            accountNoteDAO.findDistinctTags().stream().sorted().forEach(tags::add);
        } catch (RuntimeException ignored) {
        }
        return List.copyOf(tags);
    }

    /**
     * For each account whose latest suspicious-activity note has no resolved note at or after it,
     * returns that latest suspicious-activity note. Results are newest first (US-37).
     */
    public List<AccountNote> getOpenSuspiciousFlags(User employee) {
        authService.requireEmployee(employee);

        Map<Long, AccountNote> latestFlag = new HashMap<>();
        Map<Long, Instant> latestResolved = new HashMap<>();
        for (AccountNote note : accountNoteDAO.filter(false, SUSPICIOUS_TAG, RESOLVED_TAG)) {
            long accountId = note.bankAccountId();
            if (note.tags().contains(RESOLVED_TAG))
                latestResolved.merge(accountId, note.timestamp(), (a, b) -> a.isAfter(b) ? a : b);
            else if (note.tags().contains(SUSPICIOUS_TAG))
                latestFlag.merge(accountId, note, (a, b) -> a.timestamp().isAfter(b.timestamp()) ? a : b);
        }

        List<AccountNote> open = new ArrayList<>();
        latestFlag.forEach((accountId, flag) -> {
            Instant resolved = latestResolved.get(accountId);
            if (resolved == null || resolved.isBefore(flag.timestamp()))
                open.add(flag);
        });
        open.sort(Comparator.comparing(AccountNote::timestamp).reversed());
        return open;
    }


    // activity logs //

    public List<ActivityLog> getActivityForAccount(User employee, long accountId) {
        authService.requireEmployee(employee);
        requireAccount(accountId);

        return activityLogDAO.filterByBankAccount(accountId);
    }

    public List<ActivityLog> getActivityByEmployee(User employee, long employeeId) {
        authService.requireEmployee(employee);

        return activityLogDAO.filterByEmployee(employeeId);
    }

    public List<ActivityLog> getActivity(User employee, ActivityLog.ActionType actionType) {
        authService.requireEmployee(employee);
        if (actionType == null)
            throw new ValidationException("Action type is required");

        return activityLogDAO.filter(actionType);
    }

    public List<ActivityLog> getActivity(User employee, Instant start, Instant end) {
        authService.requireEmployee(employee);
        requireRange(start, end);

        return activityLogDAO.filter(start, end);
    }


    // helpers //

    /**
     * Trims, lowercases and hyphenates each tag ("  Customer_Request   " -> "customer-request"),
     * then removes duplicates while keeping the original order.
     *
     * @throws ValidationException if the list is empty or any tag is blank
     */
    protected static List<String> normalizeTags(List<String> rawTags) {
        if (rawTags == null || rawTags.isEmpty())
            throw new ValidationException("Every note needs at least one tag");

        return rawTags.stream().map(t -> {
            String tag = t == null ? "" : t.trim()
                    .toLowerCase()
                    .replaceAll("[\\s_-]+", "-")
                    .replaceAll("^-|-$", "");
            if (tag.isEmpty())
                throw new ValidationException("Tags cannot be blank");
            return tag;
        }).distinct().toList();
    }

    private static String[] searchTags(List<String> tags) {
        if (tags == null || tags.isEmpty())
            throw new ValidationException("Enter at least one tag to search for");
        return normalizeTags(tags).toArray(String[]::new);
    }

    private static String requireText(String text) {
        if (text == null || text.isBlank())
            throw new ValidationException("Note text is required");
        return text.trim();
    }

    private static void requireRange(Instant start, Instant end) {
        if (start == null || end == null)
            throw new ValidationException("Both a start and end date are required");
        if (start.isAfter(end))
            throw new ValidationException("Start date must be before end date");
    }

    private AccountNote requireNote(String noteId) {
        if (noteId == null || noteId.isBlank())
            throw new ValidationException("A note ID is required");
        return accountNoteDAO.findById(noteId.trim())
                .orElseThrow(() -> new NotFoundException("Note " + noteId + " not found"));
    }

    // follows correctsNoteId links within one account's notes; a missing link ends the walk
    private static AccountNote originalOf(AccountNote note, Map<String, AccountNote> byId) {
        AccountNote current = note;
        Set<String> seen = new HashSet<>();
        while (current.correctsNoteId() != null && seen.add(current.id())) {
            AccountNote parent = byId.get(current.correctsNoteId());
            if (parent == null)
                break;
            current = parent;
        }
        return current;
    }

    private static List<AccountNote> oldestFirst(List<AccountNote> notes) {
        return notes.stream().sorted(Comparator.comparing(AccountNote::timestamp)).toList();
    }

    // MongoDB can't enforce foreign keys into PostgreSQL, so references are checked here
    private BankAccount requireAccount(long accountId) {
        return bankAccountDAO.findById(accountId)
                .orElseThrow(() -> new NotFoundException("Account " + accountId + " not found"));
    }

    private void requireTransactionOnAccount(long transactionId, long accountId) {
        long owningAccount = transactionDAO.findById(transactionId)
                .orElseThrow(() -> new NotFoundException("Transaction " + transactionId + " not found"))
                .accountId();
        if (owningAccount != accountId)
            throw new ValidationException("Transaction " + transactionId + " does not belong to account " + accountId);
    }

    private Result<AccountNote> save(User employee, BankAccount account, AccountNote note, String logDetails) {
        boolean saved;
        try {
            saved = accountNoteDAO.create(note);
        } catch (RuntimeException e) {
            saved = false;
        }
        if (!saved)
            throw new DataAccessException("The note could not be saved, please try again.");

        return new Result<>(note, activity.record(employee, ActivityLog.ActionType.NOTE_CREATE,
                account.getId(), account.getUser().id(), logDetails));
    }
}
