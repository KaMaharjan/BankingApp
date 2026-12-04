package exception;

/**
 * Thrown for anything the user should see a message for.
 */
public abstract class BankingException extends RuntimeException {
    public BankingException(String message) {
        super(message);
    }
}
