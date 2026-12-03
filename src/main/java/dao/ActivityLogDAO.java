package dao;


import model.ActivityLog;

import java.time.Instant;
import java.util.List;


/**
 * Activity logs are an audit trail (US-40), so there is no update or delete.
 * All list results are sorted newest first.
 */
public interface ActivityLogDAO {
    boolean create(ActivityLog activityLog);
    List<ActivityLog> filterByBankAccount(long bankAccountId);
    List<ActivityLog> filterByEmployee(long employeeId);
    List<ActivityLog> filter(ActivityLog.ActionType actionType);
    List<ActivityLog> filter(Instant startDate, Instant endDate);
}
