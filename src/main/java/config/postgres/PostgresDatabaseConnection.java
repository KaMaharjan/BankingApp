package config.postgres;

import config.EnvConfig;

import java.sql.*;

public final class PostgresDatabaseConnection {

    private static Connection connection;

    public static synchronized Connection getConnection() throws SQLException {
        if (connection == null) {
            String database = EnvConfig.get("PG_DB");
            String username = EnvConfig.get("PG_USER");
            String password = EnvConfig.get("PG_PASSWORD");
            String port = EnvConfig.get("PG_PORT", "5432");
            if(database == null || username == null || password == null){
                throw new IllegalStateException(
                        "Postgres is not configured: set PG_DB, PG_USER and PG_PASSWORD in .env"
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
