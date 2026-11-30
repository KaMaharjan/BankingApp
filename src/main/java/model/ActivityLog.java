package model;

import java.time.Instant;

public record ActivityLog(
        long id,
        long employeeId,
        ActionType actionType,
        long bankAccountId,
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
}