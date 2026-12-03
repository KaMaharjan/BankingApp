package service;

import dao.BankAccountDAO;
import exception.NotFoundException;
import exception.ValidationException;
import model.BankAccount;
import model.User;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Validation and lookup helpers shared by the service classes.
 */
final class ServiceUtil {

    private ServiceUtil() {}

    /**
     * @return the trimmed text
     * @throws ValidationException with the given message if the text is null or blank
     */
    static String requireText(String text, String message) {
        if (text == null || text.isBlank())
            throw new ValidationException(message);
        return text.trim();
    }

    static void requireRange(Instant start, Instant end) {
        if (start == null || end == null)
            throw new ValidationException("Both a start and end date are required");
        if (start.isAfter(end))
            throw new ValidationException("Start date must be before end date");
    }

    // MongoDB can't enforce foreign keys into PostgreSQL, so references are checked here
    static BankAccount requireAccount(BankAccountDAO bankAccountDAO, long accountId) {
        return bankAccountDAO.findById(accountId)
                .orElseThrow(() -> new NotFoundException("Account " + accountId + " not found"));
    }

    /** A new list with the given tag first, followed by any extra tags. Not normalized. */
    static List<String> withTag(String tag, List<String> extraTags) {
        List<String> allTags = new ArrayList<>();
        allTags.add(tag);
        if (extraTags != null)
            allTags.addAll(extraTags);
        return allTags;
    }

    /**
     * Saves a note that follows a completed PostgreSQL operation. That operation is the system of record,
     * so a failed note save is returned as a warning rather than thrown.
     *
     * @return the note's own warnings on success, or {@code failureWarning} if it could not be saved
     */
    static List<String> createNoteOrWarn(NoteService noteService, User employee, long accountId, String note,
                                         List<String> tags, String failureWarning) {
        try {
            return noteService.createNote(employee, accountId, note, null, tags).warnings();
        } catch (RuntimeException e) {
            return List.of(failureWarning);
        }
    }
}
