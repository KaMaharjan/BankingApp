package model;

import org.bson.codecs.pojo.annotations.BsonId;

import java.time.Instant;
import java.util.List;
import java.util.UUID;


/**
 * Notes are append-only: a correction is saved as a new note whose correctsNoteId points at the original.
 */
public record AccountNote(
        @BsonId String id,
        long bankAccountId,
        long authorId,
        String note,
        Instant timestamp,
        Long transactionId,
        List<String> tags,
        String correctsNoteId
) {
    // pass null for id when creating a new note; one is generated client-side
    public AccountNote {
        if (id == null) id = UUID.randomUUID().toString();
        tags = tags == null ? List.of() : List.copyOf(tags);
    }

    // convenience constructor for an original (non-correction) note
    public AccountNote(String id, long bankAccountId, long authorId, String note, Instant timestamp,
                       Long transactionId, List<String> tags) {
        this(id, bankAccountId, authorId, note, timestamp, transactionId, tags, null);
    }

}
