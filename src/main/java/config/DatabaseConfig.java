package config;

import com.mongodb.client.MongoDatabase;
import config.mongo.MongoConnection;
import config.postgres.PostgresDatabaseConnection;
import dao.*;
import dao.mongo.*;
import dao.postgres.*;

import java.sql.Connection;
import java.sql.SQLException;


public final class DatabaseConfig implements AutoCloseable {

    private final Connection postgres;
    private final AccountNoteDAO accountNoteDAO;
    private final ActivityLogDAO activityLogDAO;
    private final BankAccountDAO bankAccountDAO;
    private final TransactionDAO transactionDAO;
    private final UserDAO userDAO;

    public DatabaseConfig() {
        MongoDatabase mongoDB = MongoConnection.connect();
        this.accountNoteDAO = new MongoAccountNoteDAO(mongoDB);
        this.activityLogDAO = new MongoActivityLogDAO(mongoDB);

        try {
            this.postgres = PostgresDatabaseConnection.getConnection();

            this.userDAO = new PostgresUserDAO(postgres);
            this.bankAccountDAO = new PostgresBankAccountDAO(postgres, userDAO);
            this.transactionDAO = new PostgresTransactionDAO(postgres);
        } catch (IllegalArgumentException | SQLException e) {
            this.close();
            throw new RuntimeException("Postgres was setup incorrectly.", e);
        }

    }

    public void close() {
        MongoConnection.close();
        try {
            PostgresDatabaseConnection.close();
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    public Connection postgres() {
        return postgres;
    }
    public AccountNoteDAO accountNoteDAO() {
        return accountNoteDAO;
    }
    public ActivityLogDAO activityLogDAO() {
        return activityLogDAO;
    }
    public BankAccountDAO bankAccountDAO() {
        return bankAccountDAO;
    }
    public TransactionDAO transactionDAO() {
        return transactionDAO;
    }
    public UserDAO userDAO() {
        return userDAO;
    }
}
