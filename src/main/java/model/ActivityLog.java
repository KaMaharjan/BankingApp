package model;

import org.bson.codecs.pojo.annotations.BsonId;

import java.time.Instant;
import java.util.UUID;

public record ActivityLog(
        @BsonId String id,
        long employeeId,
        ActionType actionType,
        Long bankAccountId,
        Long customerId,
        Instant timestamp,
        String details
)
{
    public enum ActionType {
        WIRE_TRANSFER,
        ACCOUNT_FREEZE,
        ACCOUNT_UNFREEZE,
        NOTE_CREATE,
        ACCOUNT_VIEW
    }

    // pass null for id when creating a new log; one is generated client-side
    public ActivityLog {
        if (id == null) id = UUID.randomUUID().toString();
    }
}