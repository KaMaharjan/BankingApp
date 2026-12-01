package dao.postgres;


import dao.UserDAO;
import database.postgres.PostgresDatabaseConnection;
import model.User;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class PostgresUserDAO implements UserDAO {
    private static final String UNIQUE_VIOLATION = "23505";

    @Override
    public boolean create(User u) {
        String sql = "INSERT INTO users (first_name, last_name, username, password, type) VALUES (?, ?, ?, ?, ?)";
        PostgresDatabaseConnection dbConnection = new PostgresDatabaseConnection();
        // nested try statements to autoclose statements
        try (
                Connection connection = dbConnection.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, u.name().firstName());
            statement.setString(2, u.name().lastName());
            statement.setString(3, u.credentials().username());
            statement.setString(4, u.credentials().password());
            statement.setString(5, u.type().name());
            return statement.executeUpdate() == 1;
        } catch (SQLException e) {
            if (UNIQUE_VIOLATION.equals(e.getSQLState())) { // username already taken
                return false;
            }
            throw new RuntimeException("Unable to create user", e);
        }
    }


    @Override
    public Optional<User> findById(long id) {
        String sql = "SELECT * FROM users  WHERE id = ?";
        PostgresDatabaseConnection dbConnection = new PostgresDatabaseConnection();
        try (
                Connection connection = dbConnection.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            statement.setLong(1, id);
            try (ResultSet rs = statement.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw new RuntimeException("Unable to find user " + id, e);
        }
    }

    @Override
    public Optional<User> findByUsername(String username) {
        String sql = "SELECT * FROM users WHERE username = ?";
        PostgresDatabaseConnection dbConnection = new PostgresDatabaseConnection();
        try (
                Connection connection = dbConnection.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            statement.setString(1, username);
            try (ResultSet rs = statement.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw new RuntimeException("Unable to find user " + username, e);
        }
    }

    @Override
    public List<User> findAll() {
        List<User> list = new ArrayList<>();
        String sql = "SELECT * FROM users";
        PostgresDatabaseConnection dbConnection = new PostgresDatabaseConnection();
        try (
                Connection connection = dbConnection.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    User u = mapRow(rs);
                    list.add(u);
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Unable to list users", e);
        }
        return list;
    }

    @Override
    public void update(User u) {
        String sql = "UPDATE users SET first_name = ?, last_name = ?, username = ? , password = ? WHERE id = ?";
        PostgresDatabaseConnection dbConnection = new PostgresDatabaseConnection();
        try (
                Connection connection = dbConnection.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            statement.setString(1, u.name().firstName());
            statement.setString(2, u.name().lastName());
            statement.setString(3, u.credentials().username());
            statement.setString(4, u.credentials().password());
            statement.setLong(5, u.id());
            if (statement.executeUpdate() == 0) {
                throw new RuntimeException("User " + u.id() + " not found");
            }
        } catch (SQLException e) {
            throw new RuntimeException("Unable to update user " + u.id(), e);
        }
    }

    @Override
    public void delete(User u) {
        String sql = "DELETE FROM users WHERE id = ?";
        PostgresDatabaseConnection dbConnection = new PostgresDatabaseConnection();
        try (
                Connection connection = dbConnection.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            statement.setLong(1, u.id());
            if (statement.executeUpdate() == 0) {
                throw new RuntimeException("User " + u.id() + " not found");
            }
        } catch (SQLException e) {
            throw new RuntimeException("Unable to delete user " + u.id(), e);
        }
    }

    private User mapRow(ResultSet rs) throws SQLException {
        return new User(
                rs.getLong("id"),
                new User.Name(rs.getString("first_name"), rs.getString("last_name")),
                new User.Credentials(rs.getString("username"), rs.getString("password")),
                User.Type.valueOf(rs.getString("type"))
        );
    }
}
