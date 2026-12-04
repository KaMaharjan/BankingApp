package service;

import dao.UserDAO;
import exception.AuthException;
import exception.NotFoundException;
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

    public User registerCustomer(String firstName, String lastName, String username, String password) {
        if (userDAO.findByUsername(username).isPresent())
            throw new AuthException("User already exists");

        // else
        User newUser = new User(
                new User.Name(firstName, lastName),
                new User.Credentials(username, hashPassword(password)),
                User.Type.CUSTOMER
        );
        User saved = userDAO.create(newUser);
        if (saved == null)
            throw new AuthException("User already exists");

        return saved;
    }

    public User login(String username, String password) {
        Optional<User> user = findUser(username);
        if (user.isEmpty() || !verifyPassword(password, user.get().credentials().password()))
            throw new AuthException("Invalid username or password, please try again.");

        // else
        return user.get();
    }


    // helper methods //

    public User requireEmployee(User user) {
        User found = requireUser(user);
        if (found.type() != User.Type.EMPLOYEE)
            throw new AuthException("User's role is not an employee");
        return found;
    }

    public User requireCustomer(User user) {
        User found = requireUser(user);
        if (found.type() != User.Type.CUSTOMER)
            throw new AuthException("User's role is not a customer");
        return found;
    }

    public User requireUser(User user) {
        if (user == null)
            throw new AuthException("You must be logged in");
        return findUser(user.id())
                .orElseThrow(() -> new NotFoundException("User not found"));
    }

    private Optional<User> findUser(String username) {
        try {
            return userDAO.findByUsername(username);
        } catch (RuntimeException e) {
            throw new Error("User lookup failed, please try again.", e);
        }
    }

    private Optional<User> findUser(long id) {
        try {
            return userDAO.findById(id);
        } catch (RuntimeException e) {
            throw new Error("User lookup failed, please try again.", e);
        }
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
