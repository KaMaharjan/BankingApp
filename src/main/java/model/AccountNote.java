package model;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public record AccountNote(
        long id,
        long bankAccountId,
        long authorId,
        String note,
        Instant timestamp,
        Optional<Long> transactionId,
        List<String> tags
) {}
