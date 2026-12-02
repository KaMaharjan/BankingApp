import config.DatabaseConfig;
import config.postgres.TransactionRunner;
import service.AccountService;
import service.AuthService;
import service.NoteService;
import service.TransactionService;

public class Main {
    static void main() {
        try (DatabaseConfig config = new DatabaseConfig()) {

            // setup service layer components //
            TransactionRunner tx = new TransactionRunner(config.sqlConnection());
            AuthService authService = new AuthService(config.userDAO());
            AccountService accountService = new AccountService(
                    config.bankAccountDAO(), config.userDAO(), config.activityLogDAO(), authService
            );
            TransactionService transactionService = new TransactionService(
                    config.bankAccountDAO(), config.transactionDAO(), config.activityLogDAO(),
                    authService, accountService, tx
            );
            NoteService noteService = new NoteService(
                    config.accountNoteDAO(), config.activityLogDAO(), config.transactionDAO(),
                    authService, accountService
            );


            // presentation layer loop - takes references to all services

            // exit program
        }
    }
}
