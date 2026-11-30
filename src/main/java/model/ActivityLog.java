package model;

import org.bson.codecs.pojo.annotations.BsonId;
import org.bson.types.ObjectId;

import java.time.Instant;

public record ActivityLog(
        @BsonId ObjectId id,
        long employeeId,
        ActionType actionType,
        long bankAccountId,
        Instant timestamp,
        String details
)
{
    // pass null for id when creating a new log; one is generated client-side
    public ActivityLog {
        if (id == null) id = new ObjectId();
    }

    public enum ActionType {
        WIRE_TRANSFER,
        ACCOUNT_FREEZE,
        ACCOUNT_UNFREEZE,
        NOTE_CREATE,
        ACCOUNT_VIEW
    }
}