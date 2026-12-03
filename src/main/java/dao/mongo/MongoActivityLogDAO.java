package dao.mongo;

import com.mongodb.MongoException;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import dao.ActivityLogDAO;
import model.ActivityLog;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static com.mongodb.client.model.Filters.*;


public class MongoActivityLogDAO implements ActivityLogDAO {

    private final MongoCollection<ActivityLog> activityLogs;

    public MongoActivityLogDAO(MongoDatabase mongoDatabase) {
        this.activityLogs = mongoDatabase.getCollection("activityLogs", ActivityLog.class);
    }

    @Override
    public boolean create(ActivityLog activityLog) {
        try {
            return activityLogs.insertOne(activityLog).wasAcknowledged();
        } catch (MongoException e) {
            throw new RuntimeException("Mongo - failed to create Activity Log: " + activityLog, e);
        }
    }

    @Override
    public List<ActivityLog> filterByBankAccount(long bankAccountId) {
        return activityLogs.find(eq("bankAccountId", bankAccountId)).into(new ArrayList<>());
    }

    @Override
    public List<ActivityLog> filterByEmployee(long employeeId) {
        return activityLogs.find(eq("employeeId", employeeId)).into(new ArrayList<>());
    }

    @Override
    public List<ActivityLog> filter(ActivityLog.ActionType actionType) {
        return activityLogs.find(eq("actionType", actionType.name())).into(new ArrayList<>());
    }

    @Override
    public List<ActivityLog> filter(Instant startDate, Instant endDate) {
        return activityLogs.find(and(
                gte("timestamp", startDate),
                lte("timestamp", endDate)
        )).into(new ArrayList<>());
    }

    @Override
    public void delete(ActivityLog activityLog) {
        try {
            activityLogs.deleteOne(eq("_id", activityLog.id()));
        } catch (MongoException e) {
            throw new RuntimeException("Mongo - failed to delete Activity Log: " + activityLog, e);
        }
    }

    @Override
    public void deleteAll(long customerId) {
        try {
            activityLogs.deleteMany(eq("customerId", customerId));
        } catch (MongoException e) {
            System.out.println("Mongo - failed to delete all logs associated with customer: " + customerId);
        }
    }
}
