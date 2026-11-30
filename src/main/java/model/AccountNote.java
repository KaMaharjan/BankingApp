package model;

import org.bson.codecs.pojo.annotations.BsonId;

import java.time.Instant;
import java.util.List;

public record AccountNote(
        @BsonId
        long id,
        long bankAccountId,
        long authorId,
        String note,
        Instant timestamp,
        Long transactionId,
        List<String> tags
) {}
