import config.DatabaseConfig;
import config.postgres.TransactionRunner;

public class Main {
    static void main() {
        try (DatabaseConfig config = new DatabaseConfig()) {
            // setup the service layer
            TransactionRunner tx = new TransactionRunner(config.sqlConnection());


            // presentation layer loop

            // exit program
        }
    }
}
