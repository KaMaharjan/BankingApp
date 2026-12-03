package service;

import dao.ActivityLogDAO;
import model.ActivityLog;
import model.User;

import java.time.Instant;
import java.util.List;

/**
 * Utility class used by services to write activity log entries.
 * PostgreSQL is the system of record, so a failed log write never throws: it is returned as a warning
 * for the service to attach to its Result.
 */
final class ActivityRecorder {

    static final String LOG_FAILED = "Action succeeded, but the activity log could not be recorded.";

    private final ActivityLogDAO activityLogDAO;

    ActivityRecorder(ActivityLogDAO activityLogDAO) {
        this.activityLogDAO = activityLogDAO;
    }

    /**
     * @return an empty list on success, or a single warning message if the entry could not be saved
     */
    List<String> record(User employee, ActivityLog.ActionType action, Long accountId, Long customerId,
                        String details) {
        try {
            ActivityLog entry = new ActivityLog(null, employee.id(), action, accountId, customerId, Instant.now(), details);
            if (activityLogDAO.create(entry))
                return List.of();
        } catch (RuntimeException ignored) {
        }
        return List.of(LOG_FAILED);
    }
}
