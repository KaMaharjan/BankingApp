package exception;

/**
 * Thrown for illegal actions (i.e. acting on frozen account, acting on closed account, insufficient funds, etc.)
 */
public class InvalidOperationException extends BankingException {
    public InvalidOperationException(String message) {
        super(message);
    }
}
