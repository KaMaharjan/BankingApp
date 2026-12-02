package service;

import dao.UserDAO;
import model.User;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Optional;

/**
 * Service for customer registration and login, employee login, as well as role checks
 */
public class AuthService {
    private static final int SALT_BYTES = 16;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserDAO userDAO;

    public AuthService(UserDAO userDAO) {
        this.userDAO = userDAO;
    }

    public User registerCustomer(String firstName, String lastName, String username, String password) throws AuthException, Error {
        if (userDAO.findByUsername(username).isPresent())
            throw new AuthException("User already exists");

        // else
        User newUser = new User(
                new User.Name(firstName, lastName),
                new User.Credentials(username, hashPassword(password)),
                User.Type.CUSTOMER
        );
        try {
            if (!userDAO.create(newUser))
                throw new AuthException("User already exists");
        } catch (AuthException authException) {
            throw authException;
        } catch (RuntimeException e) {
            throw new Error("User registration failed, please try again.", e);
        }
        return newUser;
    }

    public User login(String username, String password) throws AuthException {
        Optional<User> user = userDAO.findByUsername(username);
        if (user.isEmpty() || !verifyPassword(password, user.get().credentials().password()))
            throw new AuthException("Invalid username or password, please try again.");

        // else
        return user.get();
    }


    // helper methods //

    public boolean requireEmployee(User user) {
        Optional<User> employee = userDAO.findByUsername(user.credentials().username());
        return employee.isPresent() && employee.get().type() == User.Type.EMPLOYEE;
    }

    public boolean requireCustomer(User user) {
        Optional<User> customer = userDAO.findByUsername(user.credentials().username());
        return customer.isPresent() && customer.get().type() == User.Type.CUSTOMER;
    }


    // hashing helpers - note: Claude-generated //

    private static String hashPassword(String password) {
        byte[] salt = new byte[SALT_BYTES];
        RANDOM.nextBytes(salt);
        byte[] hash = sha256(salt, password);
        Base64.Encoder b64 = Base64.getEncoder();
        return b64.encodeToString(salt) + ":" + b64.encodeToString(hash);
    }

    private static boolean verifyPassword(String password, String stored) {
        String[] parts = stored.split(":");
        if (parts.length != 2) return false;
        Base64.Decoder b64 = Base64.getDecoder();
        byte[] salt = b64.decode(parts[0]);
        byte[] expected = b64.decode(parts[1]);
        return MessageDigest.isEqual(expected, sha256(salt, password));
    }

    private static byte[] sha256(byte[] salt, String password) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            md.update(salt);
            return md.digest(password.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
