package dao.mongo;

import com.mongodb.MongoException;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import dao.AccountNoteDAO;
import model.AccountNote;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static com.mongodb.client.model.Filters.*;
import static com.mongodb.client.model.Sorts.descending;


public class MongoAccountNoteDAO implements AccountNoteDAO {

    private final MongoCollection<AccountNote> accountNotes;

    public MongoAccountNoteDAO(MongoDatabase mongoDatabase) {
        this.accountNotes = mongoDatabase.getCollection("account_notes", AccountNote.class);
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
    public List<AccountNote> filter(long accountId) {
        return accountNotes.find(eq("bankAccountId", accountId))
                .sort(descending("timestamp")).into(new ArrayList<>());
    }

    @Override
    public List<AccountNote> filter(boolean matchAllTags, String... tags) {
        if (matchAllTags)
            return accountNotes.find(all("tags", tags)).into(new ArrayList<>());
        else
            return accountNotes.find(in("tags", tags)).into(new ArrayList<>());
    }

    @Override
    public List<AccountNote> filter(long accountId, boolean matchAllTags, String... tags) {
        if (matchAllTags) {
            return accountNotes.find(and(
                    eq("bankAccountId", accountId),
                    all("tags", tags)
            )).into(new ArrayList<>());
        } else {
            return accountNotes.find(and(
                    eq("bankAccountId", accountId),
                    in("tags", tags)
            )).into(new ArrayList<>());
        }
    }

    @Override
    public List<AccountNote> filter(Instant timestamp) {
        return accountNotes.find(eq("timestamp", timestamp)).into(new ArrayList<>());
    }

    @Override
    public void update(AccountNote accountNote) {
        try {
            accountNotes.replaceOne(eq("_id", accountNote.id()), accountNote);
        } catch (MongoException e) {
           System.out.println("Mongo - failed to update Account Note: " + accountNote);
        }
    }

    @Override
    public void delete(AccountNote accountNote) {
        try {
            accountNotes.deleteOne(eq("_id", accountNote.id()));
        } catch (MongoException e) {
            System.out.println("Mongo - failed to delete Account Note: " + accountNote);
        }
    }
}
