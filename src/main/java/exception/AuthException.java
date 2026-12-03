package exception;

/**
 * Thrown for incorrect roles, lack of ownership, bad logins
 */
public class AuthException extends BankingException {
    public AuthException(String message) {
        super(message);
    }
}
