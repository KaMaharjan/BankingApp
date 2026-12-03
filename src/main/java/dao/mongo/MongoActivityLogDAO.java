package dao.mongo;

import com.mongodb.MongoException;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import dao.ActivityLogDAO;
import exception.DataAccessException;
import model.ActivityLog;
import org.bson.conversions.Bson;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static com.mongodb.client.model.Filters.*;
import static com.mongodb.client.model.Sorts.descending;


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
            throw new DataAccessException("Mongo - failed to create Activity Log: " + activityLog, e);
        }
    }

    @Override
    public List<ActivityLog> filterByBankAccount(long bankAccountId) {
        return find(eq("bankAccountId", bankAccountId));
    }

    @Override
    public List<ActivityLog> filterByEmployee(long employeeId) {
        return find(eq("employeeId", employeeId));
    }

    @Override
    public List<ActivityLog> filter(ActivityLog.ActionType actionType) {
        return find(eq("actionType", actionType.name()));
    }

    @Override
    public List<ActivityLog> filter(Instant startDate, Instant endDate) {
        return find(and(
                gte("timestamp", startDate),
                lte("timestamp", endDate)
        ));
    }

    private List<ActivityLog> find(Bson filter) {
        try {
            return activityLogs.find(filter).sort(descending("timestamp")).into(new ArrayList<>());
        } catch (MongoException e) {
            throw new DataAccessException("Activity logs could not be loaded, please try again.", e);
        }
    }
}
