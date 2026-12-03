package model;

import java.time.Instant;
import java.util.List;
import java.util.UUID;


public record AccountNote(
        String id,
        long bankAccountId,
        long authorId,
        String note,
        Instant timestamp,
        Long transactionId,
        List<String> tags
) {
    // pass null for id when creating a new note; one is generated client-side
    public AccountNote {
        if (id == null) id = UUID.randomUUID().toString();
    }
}
