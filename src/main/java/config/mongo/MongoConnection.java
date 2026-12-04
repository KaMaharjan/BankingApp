package config.mongo;

import com.mongodb.ConnectionString;
import com.mongodb.MongoClientSettings;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoDatabase;
import config.EnvConfig;
import org.bson.Document;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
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

        return client.getDatabase(EnvConfig.get(MONGO_DB_ENV));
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
        String uri = EnvConfig.get("MONGO_URI");
        if (uri != null)
            return uri;
        // else
        String user = EnvConfig.get("MONGO_ROOT_USER");
        String pass = EnvConfig.get("MONGO_ROOT_PASSWORD");
        String port = EnvConfig.get("MONGO_PORT", "27018");
        if (user == null || pass == null)
            throw new IllegalStateException(
                    "Mongo is not configured: set MONGO_URI, or MONGO_ROOT_USER and MONGO_ROOT_PASSWORD, in .env");
        return "mongodb://" + encode(user) + ":" + encode(pass) + "@127.0.0.1:" + port
                + "/?authSource=admin&directConnection=true";
    }

    // credentials must be percent-encoded so characters like @ : / don't break the URI
    private static String encode(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8).replace("+", "%20");
    }
}
