package presentation;

import service.AuthService;

public class MainMenu {
    private final ConsoleInput in;
    private final Session session;
    private final AuthService auth;
    private final CustomerMenu customerMenu;
    private final EmployeeMenu employeeMenu;

    public MainMenu(ConsoleInput in, Session session, AuthService auth,  CustomerMenu customerMenu, EmployeeMenu employeeMenu) {
        this.in = in;
        this.session = session;
        this.auth = auth;
        this.customerMenu = customerMenu;
        this.employeeMenu = employeeMenu;

    }
    public void run() {
        boolean running = true;
        while (running) {
            System.out.println("1. Login\n2. Register\n3. Exit");
            switch (in.readInt("Choose: ")) {
                case 1 -> handleLogin();
                case 2 -> handleRegister();
                case 3 -> running = false;
                default -> System.out.println("Invalid option.");
            }
        }
    }

    private void handleLogin() {
        System.out.println("Please enter your username: ");

        System.out.println("Please enter your password: ");
        // TODO: read username/password, call auth.login(...)
        // TODO: on success, session.login(user), then route by user.type():
        //       CUSTOMER -> customerMenu.run(); EMPLOYEE -> employeeMenu.run();
        //       session.logout() when the sub-menu returns
        // TODO: on empty Optional, print "Invalid username or password."
    }

    private void handleRegister() {
        // TODO: read fields, call auth.register(...), catch exceptions and print message
    }
}
