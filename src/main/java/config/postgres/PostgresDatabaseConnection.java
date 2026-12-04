package config.postgres;

import java.sql.*;

public final class PostgresDatabaseConnection {

    private static Connection connection;

    public static synchronized Connection getConnection() throws SQLException {
        if (connection == null || connection.isClosed()) {
            String database = System.getenv("PG_DB");
            String username = System.getenv("PG_USER");
            String password = System.getenv("PG_PASSWORD");
            String port = System.getenv("PG_PORT");
            if(database == null || username == null || password == null || port == null){
                throw new IllegalStateException(
                        "Database env variables are not configured."
                );
            }
            String url = "jdbc:postgresql://127.0.0.1:" + port + "/" + database;

            connection = DriverManager.getConnection(url, username, password);
        }

        return connection;
    }

    public static synchronized void close() throws SQLException {
        if (connection != null) {
            connection.close();
            connection = null;
        }
    }


}
