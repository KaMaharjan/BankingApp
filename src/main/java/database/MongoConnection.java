package database;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoDatabase;


public class MongoConnection {

    private static MongoClient mongoClient;

    public static MongoDatabase connect(String databaseName) throws IllegalStateException {
        if (mongoClient == null) {
            String uri = loadURIFromDotEnvFile();

            if (uri == null || uri.isEmpty()) {
                throw new IllegalStateException();
            }

            mongoClient = MongoClients.create(uri);
        }

        return mongoClient.getDatabase(databaseName);
    }

    public static void close() {
        if (mongoClient != null) {
            mongoClient.close();
            mongoClient = null;
        }
    }

    private static String loadURIFromDotEnvFile() {
        return ""; // TODO
    }
}
