package dao;

import model.AccountNote;

import java.time.Instant;
import java.util.List;
import java.util.Optional;


public interface AccountNoteDAO {
    boolean create(AccountNote accountNote);
    Optional<AccountNote> findById(String id);
    List<AccountNote> filter(long accountId);
    List<AccountNote> filter(boolean matchAllTags, String... tags);
    List<AccountNote> filter(long accountId, boolean matchAllTags, String... tags);
    List<AccountNote> filterByAuthor(long authorId);
    List<AccountNote> filter(long accountId, Instant start, Instant end);
    List<AccountNote> findCorrections(String noteId); // notes whose correctsNoteId is noteId (direct only)
    List<String> findDistinctTags();
}
