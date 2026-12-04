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

//    public void display(){
//        String sql = "SELECT * FROM public.customers";
//        try(Connection con = getConnection();
//            PreparedStatement preparedStatement = con.prepareStatement(sql);
//            ResultSet rs = preparedStatement.executeQuery()) {
//            while (rs.next()) {
//                int id = rs.getInt("id");
//                String firstName = rs.getString("first_name");
//                String lastName = rs.getString("last_name");
//                String email = rs.getString("email");
//                String phone = rs.getString("phone");
//                System.out.println(id + " " + firstName + " " + lastName + " " + email + " " + phone);
//            }
//        }catch (SQLException e){
//            e.printStackTrace();
//        }
//    }
//
//    public static void main(String[] args) {
//        PostgresDatabaseConnection db = new PostgresDatabaseConnection();
//        try(Connection con = db.getConnection();){
//            System.out.println("Connected to the database: " + con.getCatalog());
//        }catch(SQLException e){
//            e.printStackTrace();
//        }
//        db.display();
//    }
}
