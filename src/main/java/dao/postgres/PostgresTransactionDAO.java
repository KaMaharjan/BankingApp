package dao.postgres;

import dao.TransactionDAO;
import database.postgres.PostgresDatabaseConnection;
import model.Transaction;
import model.User;

import java.sql.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Optional;

public class PostgresTransactionDAO implements TransactionDAO {
    @Override
    public boolean create(Transaction transaction) { // using account_transaction as the table name for now, can replace if needed
        String sql = "INSERT INTO account_transaction (account_id, amount, type, balance_after, created_at) VALUES (?, ?, ?, ?, ?)";
        PostgresDatabaseConnection dbConnection = new PostgresDatabaseConnection();
        try(
            Connection connection = dbConnection.getConnection();
            PreparedStatement statement = connection.prepareStatement(sql)
        ){
            statement.setLong(1, transaction.accountId());
            statement.setBigDecimal(2, transaction.amount());
            statement.setString(3, transaction.type().name());
            statement.setBigDecimal(4, transaction.balance());
            statement.setTimestamp(5, Timestamp.from(transaction.date()));
            return statement.executeUpdate() == 1;
        }catch(SQLException e){
            throw new RuntimeException("Unable to create transaction.", e);
        }
    }

    @Override
    public Optional<Transaction> findById(long id) {
        String sql = "SELECT * FROM account_transaction WHERE id = ?";
        PostgresDatabaseConnection dbConnection = new PostgresDatabaseConnection();
        try(
                Connection connection = dbConnection.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)
        ){
            statement.setLong(1, id);
            try(ResultSet rs = statement.executeQuery()){
                if(rs.next()){
                    return Optional.of(mapRows(rs));
                }
                return Optional.empty();
            }
        }catch(SQLException e){
            throw new RuntimeException("Unable to find transaction " + id, e);
        }
    }

    @Override
    public List<Transaction> findByAccountId(long id) {
        List<Transaction> transactions = new ArrayList<>();
        String sql =  "SELECT * FROM account_transaction WHERE account_id = ? ORDER BY created_at DESC, id DESC";
        PostgresDatabaseConnection dbConnection = new PostgresDatabaseConnection();
        try(
                Connection connection = dbConnection.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)
        ){
            statement.setLong(1, id);
            try(ResultSet rs = statement.executeQuery()){
                while(rs.next()){
                    transactions.add(mapRows(rs));
                }
            }
        }catch(SQLException e){
            throw new RuntimeException("Unable to find transactions for account " + id, e);
        }
        return transactions;
    }

    @Override
    public List<Transaction> filter(Instant start, Instant end) {
        List<Transaction> transactions = new ArrayList<>();
        String sql =  "SELECT * FROM account_transaction WHERE created_at >= ? AND created_at < ? ORDER BY created_at DESC, id DESC";
        PostgresDatabaseConnection dbConnection = new PostgresDatabaseConnection();
        try(
                Connection connection = dbConnection.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)
        ){
            statement.setTimestamp(1, Timestamp.from(start));
            statement.setTimestamp(2, Timestamp.from(end));
            try(ResultSet rs = statement.executeQuery()){
                while(rs.next()){
                    transactions.add(mapRows(rs));
                }
            }
        }catch(SQLException e){
            throw new RuntimeException("Unable to find transactions within time frame " + start + " to " + end, e);
        }
        return transactions;
    }

    @Override
    public List<Transaction> filter(Transaction.Type type) {
        List<Transaction> transactions = new ArrayList<>();
        String sql =  "SELECT * FROM account_transaction WHERE type = ? ORDER BY created_at DESC, id DESC";
        PostgresDatabaseConnection dbConnection = new PostgresDatabaseConnection();
        try(
                Connection connection = dbConnection.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)
        ){
            statement.setString(1, type.name());
            try(ResultSet rs = statement.executeQuery()){
                while(rs.next()){
                    transactions.add(mapRows(rs));
                }
            }
        }catch(SQLException e){
            throw new RuntimeException("Unable to find transactions with the type " + type, e);
        }
        return transactions;
    }

    private Transaction mapRows(ResultSet rs) throws SQLException {
        return new Transaction(
                rs.getLong("id"),
                rs.getLong("account_id"),
                rs.getBigDecimal("amount"),
                rs.getTimestamp("created_at").toInstant(),
                Transaction.Type.valueOf(rs.getString("type")),
                rs.getBigDecimal("balance_after")
        );
    }
}
