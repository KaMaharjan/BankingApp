package dao.postgres;

import dao.BankAccountDAO;
import dao.CustomerDAO;
import database.postgres.PostgresDatabaseConnection;
import model.BankAccount;
import model.Customer;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class PostgresBankAccountDAO implements BankAccountDAO {
    private final CustomerDAO customerDAO = new PostgresCustomerDAO();
    @Override
    public boolean create(BankAccount bankAccount) {
        String sql = "INSERT INTO bank_account (customer_id, account_type) VALUES (?, ?)";
        PostgresDatabaseConnection dbConnection = new PostgresDatabaseConnection();
        try (
                Connection connection = dbConnection.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            statement.setLong(1, bankAccount.getCustomer().getId());
            statement.setString(2, bankAccount.type.name());
            return statement.executeUpdate() == 1;
        } catch (SQLException e){
            throw new RuntimeException("Unable to create bank account: " + e.getMessage());
        }
    }

    @Override
    public Optional<BankAccount> findById(long id) {
        String sql = "SELECT * FROM bank_account WHERE id = ?";

        PostgresDatabaseConnection dbConnection = new PostgresDatabaseConnection();
        try (
            Connection connection = dbConnection.getConnection();
            PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            statement.setLong(1, id);
            try(ResultSet rs = statement.executeQuery()){
                if(rs.next()) {
                    Customer customer = customerDAO.findById(rs.getLong("customer_id")).orElseThrow(()
                            -> new RuntimeException("Customer not found."));
                    return Optional.of(new BankAccount(
                            customer,
                            rs.getLong("id"),
                            rs.getString("account_type").toLowerCase(),
                            rs.getBigDecimal("balance"),
                            BankAccount.Status.valueOf(rs.getString("status"))
                    ));
                }
                return Optional.empty();
            }
        } catch (SQLException e){
            throw new RuntimeException("Failed to find bank account " + id + e.getMessage());
        }
    }

    @Override
    public List<BankAccount> findByCustomerId(long id) {
        List<BankAccount> list = new ArrayList<>();
        String sql = "SELECT * FROM bank_account WHERE customer_id = ?";

        PostgresDatabaseConnection dbConnection = new PostgresDatabaseConnection();
        try (
            Connection connection = dbConnection.getConnection();
            PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            statement.setLong(1, id);
            try(ResultSet rs = statement.executeQuery()){
                while(rs.next()) {
                    Customer customer = customerDAO.findById(rs.getLong("customer_id")).orElseThrow(()
                            -> new RuntimeException("Customer not found."));
                    BankAccount ba = new BankAccount(
                            customer,
                            rs.getLong("id"),
                            rs.getString("account_type").toLowerCase(),
                            rs.getBigDecimal("balance"),
                            BankAccount.Status.valueOf(rs.getString("status"))
                    );
                    list.add(ba);
                }
            }
        } catch (SQLException e){
            throw new RuntimeException("Unable to find accounts for customer " + id + e.getMessage());
        }
        return list;
    }

    @Override
    public List<BankAccount> findAll() {
        List<BankAccount> list = new ArrayList<>();
        String sql = "SELECT * FROM bank_account";
        PostgresDatabaseConnection dbConnection = new PostgresDatabaseConnection();
        try (
            Connection connection = dbConnection.getConnection();
            PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            try(ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    Customer customer = customerDAO.findById(rs.getLong("customer_id")).orElseThrow(()
                            -> new RuntimeException("Customer not found."));
                    BankAccount ba = new BankAccount(
                            customer,
                            rs.getLong("id"),
                            rs.getString("account_type").toLowerCase(),
                            rs.getBigDecimal("balance"),
                            BankAccount.Status.valueOf(rs.getString("status"))
                    );
                    list.add(ba);
                }
            }
        } catch (SQLException e){
            throw new RuntimeException("Unable to list bank accounts: " + e.getMessage());
        }
        return list;
    }

    @Override
    public void update(BankAccount bankAccount) {
        String sql = "UPDATE bank_account SET balance = ?, status = ? WHERE id = ?";
        PostgresDatabaseConnection dbConnection = new PostgresDatabaseConnection();
        try (
            Connection connection = dbConnection.getConnection();
            PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            statement.setBigDecimal(1, bankAccount.getBalance());
            statement.setString(2, bankAccount.status.name());
            statement.setLong(3, bankAccount.getId());
            if(statement.executeUpdate() == 0){
                System.out.println("Bank account " + bankAccount.getId() + " not found.");
            }
        } catch (SQLException e){
            throw new RuntimeException("Could not update bank account: " + bankAccount.getId(), e);
        }
    }

    @Override
    public void delete(BankAccount bankAccount) {
        String sql = "DELETE FROM bank_account WHERE id = ?";
        PostgresDatabaseConnection dbConnection = new PostgresDatabaseConnection();
        try (
            Connection connection = dbConnection.getConnection();
            PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            statement.setLong(1, bankAccount.getId());
            if(statement.executeUpdate() == 0){
                System.out.println("Bank account " + bankAccount.getId() + " not found.");
            }
        } catch (SQLException e){
            throw new RuntimeException("Could not delete account: " + bankAccount.getId(), e);
        }
    }
}
