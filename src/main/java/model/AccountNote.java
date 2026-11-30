package model;

import org.bson.codecs.pojo.annotations.BsonId;
import org.bson.types.ObjectId;

import java.time.Instant;
import java.util.List;


public record AccountNote(
        @BsonId ObjectId id,
        long bankAccountId,
        long authorId,
        String note,
        Instant timestamp,
        Long transactionId,
        List<String> tags
) {
    // pass null for id when creating a new note; one is generated client-side
    public AccountNote {
        if (id == null) id = new ObjectId();
    }
}
