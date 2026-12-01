package dao.postgres;

import dao.CustomerDAO;
import database.postgres.PostgresDatabaseConnection;
import model.BankAccount;
import model.Customer;
import model.User;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class PostgresCustomerDAO implements CustomerDAO {
    @Override
    public boolean create(Customer customer) {
        String sql = "INSERT INTO users (first_name, last_name, username, password) VALUES (?, ?, ?, ?)";
        String sql2 = "INSERT INTO customer (id) VALUES (?)";
        PostgresDatabaseConnection dbConnection = new PostgresDatabaseConnection();
        // nested try statements to autoclose statements
        try(
            Connection connection = dbConnection.getConnection();
            PreparedStatement userStatement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);)
        {
            connection.setAutoCommit(false);
            try{
                userStatement.setString(1, customer.getName().firstName());
                userStatement.setString(2, customer.getName().lastName());
                userStatement.setString(3, customer.getCredentials().username());
                userStatement.setString(4, customer.getCredentials().password());
                userStatement.executeUpdate();
                try(ResultSet rs = userStatement.getGeneratedKeys();
                    PreparedStatement customerStatement = connection.prepareStatement(sql2);) {
                    if (rs.next()) {
                        long id = rs.getLong(1);
                        customerStatement.setLong(1, id);
                        customerStatement.executeUpdate();
                        connection.commit();
                        return true;
                    }
                    throw new RuntimeException("Unable to insert customer record: no generated key returned");
                }
            }catch(SQLException | RuntimeException e){
                try{
                    connection.rollback();
                }catch(SQLException rollbackException){
                    e.addSuppressed(rollbackException);
                }
                throw e;
            }
        } catch (SQLException e){
            throw new RuntimeException("Unable to create customer", e);
        }
    }

    @Override
    public Optional<Customer> findById(long id) {
        String sql = "SELECT c.id AS customer_id, u.first_name, u.last_name, u.username, u.password FROM customer c JOIN users u ON c.id = u.id WHERE c.id = ?";
        PostgresDatabaseConnection dbConnection = new PostgresDatabaseConnection();
        try(
            Connection connection = dbConnection.getConnection();
            PreparedStatement statement = connection.prepareStatement(sql)
        ){
            statement.setLong(1, id);
            try(ResultSet rs = statement.executeQuery()){
                if(rs.next()) {
                    User.Name n = new User.Name(rs.getString("first_name"), rs.getString("last_name"));
                    User.Credentials cr = new User.Credentials(rs.getString("username"), rs.getString("password"));
                    return Optional.of(new Customer( rs.getLong("customer_id"), n, cr));
                }
                return Optional.empty();
            }
        }catch(SQLException e){
            throw new RuntimeException("Unable to find customer " + id, e);
        }
    }

    @Override
    public List<Customer> findAll() {
        List<Customer> list = new ArrayList<>();
        String sql = "SELECT c.id AS customer_id, u.first_name, u.last_name, u.username, u.password FROM customer c JOIN users u ON c.id = u.id";
        PostgresDatabaseConnection dbConnection = new PostgresDatabaseConnection();
        try(
            Connection connection = dbConnection.getConnection();
            PreparedStatement statement = connection.prepareStatement(sql);
            ){
            try(ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    User.Name n = new User.Name(rs.getString("first_name"), rs.getString("last_name"));
                    User.Credentials cr = new User.Credentials(rs.getString("username"), rs.getString("password"));
                    Customer c = new Customer(rs.getLong("customer_id"), n, cr);
                    list.add(c);
                }
            }
        }catch(SQLException e){
            throw new RuntimeException("Unable to list customers", e);
        }
        return list;
    }

    @Override
    public void update(Customer customer) {
        String sql = "UPDATE users SET first_name = ?, last_name = ?, username = ? , password = ? WHERE id = ?";
        PostgresDatabaseConnection dbConnection = new PostgresDatabaseConnection();
        try (
            Connection connection = dbConnection.getConnection();
            PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            statement.setString(1, customer.getName().firstName());
            statement.setString(2, customer.getName().lastName());
            statement.setString(3, customer.getCredentials().username());
            statement.setString(4, customer.getCredentials().password());
            statement.setLong(5, customer.getId());
            if(statement.executeUpdate() == 0){
                throw new RuntimeException("Customer " + customer.getId() + " not found");
            }
        } catch (SQLException e){
            throw new RuntimeException("Unable to update customer " + customer.getId(), e);
        }
    }

    @Override
    public void delete(Customer customer) {
        boolean hasAccounts = false;
        String sql = "DELETE FROM customer WHERE id = ?";
        String check = "SELECT EXISTS ( SELECT 1 FROM bank_account WHERE customer_id = ?);";
        PostgresDatabaseConnection dbConnection = new PostgresDatabaseConnection();
        try (
            Connection connection = dbConnection.getConnection();
            PreparedStatement statement = connection.prepareStatement(sql);
            PreparedStatement checkAccount = connection.prepareStatement(check)
        ) {
            checkAccount.setLong(1, customer.getId());
            try(ResultSet rs = checkAccount.executeQuery()) {
                if(rs.next()) {
                    hasAccounts = rs.getBoolean(1);
                }else{
                    throw new RuntimeException("Unable to check customer accounts.");
                }
            }
            statement.setLong(1, customer.getId());
            if(hasAccounts){
                throw new RuntimeException("Unable to delete customer with existing bank accounts.");
            }else{
                if(statement.executeUpdate() == 0){
                    throw new RuntimeException("ID not found.");
                }
            }
        } catch (SQLException e){
            throw new RuntimeException("Unable to delete customer.", e);
        }
    }
}
