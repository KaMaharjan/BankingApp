package dao;

import model.AccountNote;

import java.time.Instant;
import java.util.List;

public interface AccountNoteDAO {
    boolean create(AccountNote accountNote);
    List<AccountNote> filter(long accountId);
    List<AccountNote> filter(boolean matchAllTags, String... tags);
    List<AccountNote> filter(long accountId, boolean matchAllTags, String... tags);
    List<AccountNote> filter(Instant timestamp);
    void update(AccountNote accountNote);
    void delete(AccountNote accountNote);
}
