package config.mongo;

import com.mongodb.ConnectionString;
import com.mongodb.MongoClientSettings;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoDatabase;
import org.bson.Document;

import java.util.concurrent.TimeUnit;


public final class MongoConnection {

    private static MongoClient client;
    private static final String MONGO_DB_ENV = "MONGO_DB";

    public static synchronized MongoDatabase connect() {
        if (client == null) {
            MongoClientSettings settings = MongoClientSettings.builder()
                    .applyConnectionString(new ConnectionString(buildURI()))
                    .applyToClusterSettings(b -> b.serverSelectionTimeout(5, TimeUnit.SECONDS))
                    .build();
            client = MongoClients.create(settings);
        }

        return client.getDatabase(System.getenv(MONGO_DB_ENV));
    }

    public static synchronized void close() {
        if (client != null) {
            client.close();
            client = null;
        }
    }

    // throws MongoException if server ping fails
    private static void ping(MongoDatabase db) {
        db.runCommand(new Document("ping", 1));
    }

    private static String buildURI() {
        String uri = System.getenv("MONGO_URI");
        if (uri != null && !uri.isBlank())
            return uri;
        // else
        String user = System.getenv("MONGO_ROOT_USER");
        String pass = System.getenv("MONGO_ROOT_PASSWORD");
        String port = System.getenv().getOrDefault("MONGO_PORT", "27017");
        if (user == null || pass == null)
            throw new IllegalStateException("Mongo env variables are not configured correctly.");
        return "mongodb://" + user + ":" + pass + "@127.0.0.1:" + port
                + "/?authSource=admin&directConnection=true";
    }
}
