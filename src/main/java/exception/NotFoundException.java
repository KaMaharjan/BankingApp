package exception;

/**
 * Thrown for data (i.e. accounts) that don't exist
 */
public class NotFoundException extends BankingException {
    public NotFoundException(String message) {
        super(message);
    }
}
