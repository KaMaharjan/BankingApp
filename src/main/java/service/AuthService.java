package service;

import dao.UserDAO;
import model.User;

/**
 * Service for customer registration and login, employee login, as well as role checks
 */
public class AuthService {

    private final UserDAO userDAO;

    public AuthService(UserDAO userDAO) {
        this.userDAO = userDAO;
    }

    public User registerCustomer(String firstName, String lastName, String username, String password) {
        throw new UnsupportedOperationException();
    }

    public User login(String username, String password) {
        throw new UnsupportedOperationException();
    }
}
