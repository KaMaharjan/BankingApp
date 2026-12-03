package presentation;

import service.AccountService;

public class EmployeeMenu {
    private final ConsoleInput in;
    private final Session session;
    private final AccountService employees;

    // constructor
    public EmployeeMenu(ConsoleInput in, Session session, AccountService employees) {
        this.in = in;
        this.session = session;
        this.employees = employees;
    }
    public void run() {
        boolean loggedIn = true;
        while (loggedIn) {
            System.out.println("1. View accounts\n2. Open account\n3. Deposit\n4. Withdraw\n"
                    + "5. Transfer\n6. Transaction history\n7. Logout");
            try {
                switch (in.readInt("Choose: ")) {
                    case 1 -> { /* TODO */ }
                    case 2 -> { /* TODO */ }
                    case 3 -> { /* TODO */ }
                    case 4 -> { /* TODO */ }
                    case 5 -> { /* TODO */ }
                    case 6 -> { /* TODO */ }
                    case 7 -> loggedIn = false;
                    default -> System.out.println("Invalid option.");
                }
            } catch (RuntimeException e) {
                System.out.println("Error: " + e.getMessage());
            }
        }
    }
}
