package dao.postgres;

import dao.EmployeeDAO;
import database.postgres.PostgresDatabaseConnection;
import model.Employee;
import model.User;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class PostgresEmployeeDAO implements EmployeeDAO {
    @Override
    public boolean create(Employee emp) {
        String sql = "INSERT INTO users (first_name, last_name, username, password) VALUES (?, ?, ?, ?)";
        String sql2 = "INSERT INTO employee (id) VALUES (?)";
        PostgresDatabaseConnection dbConnection = new PostgresDatabaseConnection();
        // nested try statements to autoclose statements
        try(
                Connection connection = dbConnection.getConnection();
                PreparedStatement userStatement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS))
        {
            connection.setAutoCommit(false);
            try{
                userStatement.setString(1, emp.getName().firstName());
                userStatement.setString(2, emp.getName().lastName());
                userStatement.setString(3, emp.getCredentials().username());
                userStatement.setString(4, emp.getCredentials().password());
                userStatement.executeUpdate();
                try(ResultSet rs = userStatement.getGeneratedKeys();
                    PreparedStatement employeeStatement = connection.prepareStatement(sql2);) {
                    if (rs.next()) {
                        long id = rs.getLong(1);
                        employeeStatement.setLong(1, id);
                        employeeStatement.executeUpdate();
                        connection.commit();
                        return true;
                    }
                    throw new RuntimeException("Unable to insert employee record: no generated key returned");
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
            if("25303".equals(e.getSQLState())){ // 25303 = unique violation
                return false;
            }
            throw new RuntimeException("Unable to create employee", e);
        }
    }

    @Override
    public Optional<Employee> findById(long id) {
        String sql = "SELECT e.id, u.first_name, u.last_name, u.username, u.password FROM employee e JOIN users u ON e.id = u.id WHERE e.id = ?";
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
                    return Optional.of(new Employee( rs.getLong("id"), n, cr));
                }
                return Optional.empty();
            }
        }catch(SQLException e){
            throw new RuntimeException("Unable to find employee " + id, e);
        }
    }

    @Override
    public List<Employee> findAll() {
        List<Employee> list = new ArrayList<>();
        String sql = "SELECT e.id, u.first_name, u.last_name, u.username, u.password FROM employee e JOIN users u ON e.id = u.id";
        PostgresDatabaseConnection dbConnection = new PostgresDatabaseConnection();
        try(
                Connection connection = dbConnection.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)
        ){
            try(ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    User.Name n = new User.Name(rs.getString("first_name"), rs.getString("last_name"));
                    User.Credentials cr = new User.Credentials(rs.getString("username"), rs.getString("password"));
                    Employee emp = new Employee(rs.getLong("id"), n, cr);
                    list.add(emp);
                }
            }
        }catch(SQLException e){
            throw new RuntimeException("Unable to list employees", e);
        }
        return list;
    }

    @Override
    public void update(Employee employee) {
        String sql = "UPDATE users SET first_name = ?, last_name = ?, username = ? , password = ? WHERE id = ?";
        PostgresDatabaseConnection dbConnection = new PostgresDatabaseConnection();
        try (
                Connection connection = dbConnection.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            statement.setString(1, employee.getName().firstName());
            statement.setString(2, employee.getName().lastName());
            statement.setString(3, employee.getCredentials().username());
            statement.setString(4, employee.getCredentials().password());
            statement.setLong(5, employee.getId());
            if(statement.executeUpdate() == 0){
                throw new RuntimeException("Employee " + employee.getId() + " not found");
            }
        } catch (SQLException e){
            throw new RuntimeException("Unable to update employee " + employee.getId(), e);
        }
    }

    @Override
    public void delete(Employee employee) {
        boolean hasAccounts = false;
        String sqlEmp = "DELETE FROM employee WHERE id = ?";
        String sqlUser = "DELETE FROM users WHERE id = ?";
        PostgresDatabaseConnection dbConnection = new PostgresDatabaseConnection();
        try (
                Connection connection = dbConnection.getConnection();
                PreparedStatement empStatement = connection.prepareStatement(sqlEmp);
                PreparedStatement userStatement = connection.prepareStatement(sqlUser);
        ) {
            connection.setAutoCommit(false);
            try{
                empStatement.setLong(1, employee.getId());
                if(empStatement.executeUpdate() == 0) {
                    throw new RuntimeException("Employee " + employee.getId() + " not found");
                }
                userStatement.setLong(1, employee.getId());
                if(userStatement.executeUpdate() == 0) {
                    throw new RuntimeException("User " + employee.getId() + " not found");
                }
                connection.commit();
            }catch (SQLException | RuntimeException e){
                try{
                    connection.rollback();
                }catch(SQLException rollbackException){
                    e.addSuppressed(rollbackException);
                }
                throw e;
            }
        } catch (SQLException e){
            throw new RuntimeException("Unable to delete customer.", e);
        }
    }
}
