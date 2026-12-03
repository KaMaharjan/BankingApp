import config.DatabaseConfig;
import config.postgres.TransactionRunner;
import presentation.*;
import service.*;

public class Main {
    static void main() {
        try (DatabaseConfig config = new DatabaseConfig()) {

            // setup service layer components //
            TransactionManager tx = new TransactionRunner(config.sqlConnection());
            AuthService authService = new AuthService(config.userDAO());
            NoteService noteService = new NoteService(
                    config.accountNoteDAO(), config.activityLogDAO(), config.transactionDAO(),
                    config.bankAccountDAO(), authService
            );
            AccountService accountService = new AccountService(
                    config.bankAccountDAO(), config.userDAO(), config.activityLogDAO(), authService, noteService
            );
            TransactionService transactionService = new TransactionService(
                    config.bankAccountDAO(), config.transactionDAO(), config.activityLogDAO(),
                    authService, accountService, noteService, tx
            );


            // presentation layer loop - takes references to all services
            ConsoleInput in = new ConsoleInput();
            Session session = new Session();
            CustomerMenu customerMenu = new CustomerMenu(in, session, accountService, transactionService);
            EmployeeMenu employeeMenu = new EmployeeMenu(in, session, accountService, transactionService, noteService);
            MainMenu mainMenu = new MainMenu(in, session, authService, customerMenu, employeeMenu);

            mainMenu.run();
            // exit program
            System.exit(0);
        }
    }
}
