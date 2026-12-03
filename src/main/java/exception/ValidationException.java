package exception;

/**
 * Thrown for bad input (i.e. blank input, forgetting tags on notes, negative values)
 */
public class ValidationException extends BankingException {
    public ValidationException(String message) {
        super(message);
    }
}
