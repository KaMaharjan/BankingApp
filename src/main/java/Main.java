import config.DatabaseConfig;
import config.postgres.TransactionRunner;
import presentation.*;
import service.*;

public class Main {
    static void main(String[] args) {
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
            ConsoleInput in = new ConsoleInput();
            Session session = new Session();
            CustomerMenu customerMenu = new CustomerMenu(in, session, accountService);
            EmployeeMenu employeeMenu = new EmployeeMenu(in, session, accountService);
            MainMenu mainMenu = new MainMenu(in, session, authService, customerMenu, employeeMenu);

            mainMenu.run();
            // exit program
            System.exit(0);
        }
    }
}
