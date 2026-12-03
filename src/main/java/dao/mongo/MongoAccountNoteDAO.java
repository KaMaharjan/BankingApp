package dao.mongo;

import com.mongodb.MongoException;
import com.mongodb.client.FindIterable;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import dao.AccountNoteDAO;
import exception.DataAccessException;
import model.AccountNote;
import org.bson.conversions.Bson;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

import static com.mongodb.client.model.Filters.*;
import static com.mongodb.client.model.Sorts.descending;


public class MongoAccountNoteDAO implements AccountNoteDAO {

    private final MongoCollection<AccountNote> accountNotes;

    public MongoAccountNoteDAO(MongoDatabase mongoDatabase) {
        // collection name must match db/mongo/01_init.js, which defines the validator and indexes
        this.accountNotes = mongoDatabase.getCollection("accountNotes", AccountNote.class);
    }

    @Override
    public boolean create(AccountNote accountNote) {
        try {
            return accountNotes.insertOne(accountNote).wasAcknowledged();
        } catch (MongoException e) {
            System.out.println("Mongo - failed to create Account Note: " + accountNote);
            return false;
        }
    }

    @Override
    public Optional<AccountNote> findById(String id) {
        return query(() -> Optional.ofNullable(accountNotes.find(eq("_id", id)).first()));
    }

    @Override
    public List<AccountNote> filter(long accountId) {
        return find(eq("bankAccountId", accountId));
    }

    @Override
    public List<AccountNote> filter(boolean matchAllTags, String... tags) {
        return find(tagFilter(matchAllTags, tags));
    }

    @Override
    public List<AccountNote> filter(long accountId, boolean matchAllTags, String... tags) {
        return find(and(eq("bankAccountId", accountId), tagFilter(matchAllTags, tags)));
    }

    @Override
    public List<AccountNote> filterByAuthor(long authorId) {
        return find(eq("authorId", authorId));
    }

    @Override
    public List<AccountNote> filter(long accountId, Instant start, Instant end) {
        return find(and(
                eq("bankAccountId", accountId),
                gte("timestamp", start),
                lte("timestamp", end)
        ));
    }

    @Override
    public List<AccountNote> findCorrections(String noteId) {
        return find(eq("correctsNoteId", noteId));
    }

    @Override
    public List<String> findDistinctTags() {
        return query(() -> accountNotes.distinct("tags", String.class).into(new ArrayList<>()));
    }


    // helpers //

    private static Bson tagFilter(boolean matchAllTags, String... tags) {
        return matchAllTags ? all("tags", tags) : in("tags", tags);
    }

    private List<AccountNote> find(Bson filter) {
        return query(() -> {
            FindIterable<AccountNote> results = accountNotes.find(filter).sort(descending("timestamp"));
            return results.into(new ArrayList<>());
        });
    }

    private static <T> T query(Supplier<T> query) {
        try {
            return query.get();
        } catch (MongoException e) {
            throw new DataAccessException("Notes could not be loaded, please try again.", e);
        }
    }
}
