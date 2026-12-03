package presentation;

import exception.AuthException;
import model.User;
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
        String username = in.readString("Please enter your username:");
        String password = in.readString("Please enter your password:");
        try{
            User user = auth.login(username,password);
            session.login(user);
        }catch(AuthException e){
            System.out.println("Invalid username or password.");
            return;
        }
        try{
            if(session.getCurrentUser().type() == User.Type.CUSTOMER){
                customerMenu.run();
            }else{
                employeeMenu.run();
            }
        }finally{
            session.logout();
        }
    }

    private void handleRegister() {
        String fName = in.readString("Please enter your first name:");
        String lName = in.readString("Please enter your last name:");
        String username = in.readString("Please enter your username:");
        String password = in.readString("Please enter your password:");
        User newCustomer;
        try{
            newCustomer = auth.registerCustomer(fName, lName, username, password);
        }catch(AuthException e){
            System.out.println("Registration failed.");
            return;
        }

        session.login(newCustomer);
        System.out.println("Registration successful. Welcome, " + fName + "!");
        try{
            customerMenu.run();
        }finally{
            session.logout();
        }

    }
}
