package config;

import com.mongodb.client.MongoDatabase;
import config.mongo.MongoConnection;
import dao.*;
import dao.mongo.MongoAccountNoteDAO;
import dao.mongo.MongoActivityLogDAO;
import dao.postgres.PostgresBankAccountDAO;
import dao.postgres.PostgresCustomerDAO;
import dao.postgres.PostgresEmployeeDAO;
import dao.postgres.PostgresTransactionDAO;

public final class ConnectionConfig {

    public ConnectionConfig() {
        MongoDatabase mongoDB = MongoConnection.connect();
        AccountNoteDAO accountNoteDAO = new MongoAccountNoteDAO(mongoDB);
        ActivityLogDAO activityLogDAO = new MongoActivityLogDAO(mongoDB);

        BankAccountDAO bankAccountDAO = new PostgresBankAccountDAO();
        CustomerDAO customerDAO = new PostgresCustomerDAO();
        EmployeeDAO employeeDAO = new PostgresEmployeeDAO();
        TransactionDAO transactionDAO = new PostgresTransactionDAO();
    }
}
