package config.postgres;

import java.sql.*;

public final class PostgresDatabaseConnection {

    private static Connection connection;

    public static synchronized Connection getConnection() throws SQLException {
        if (connection == null) {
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
