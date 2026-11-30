package dao;


import model.ActivityLog;

import java.time.Instant;
import java.util.List;


public interface ActivityLogDAO {
    boolean create(ActivityLog activityLog);
    List<ActivityLog> filterByBankAccount(long bankAccountId);
    List<ActivityLog> filterByEmployee(long employeeId);
    List<ActivityLog> filter(ActivityLog.ActionType actionType);
    List<ActivityLog> filter(Instant startDate, Instant endDate);
    void delete(ActivityLog activityLog);
    void deleteAll(long bankAccountId);
}
