package exception;

/**
 * Exceptions occurring from infrastructure issues, not the user's fault.
 * Should be thrown by DAOs where appropriate.
 */
public class DataAccessException extends RuntimeException {
    public DataAccessException(String message) {
        super(message);
    }

    public DataAccessException(String message, Throwable cause) {
        super(message, cause);
    }
}
