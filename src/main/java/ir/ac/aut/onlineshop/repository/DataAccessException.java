package ir.ac.aut.onlineshop.repository;

/**
 * Thrown by every repository method when reading or writing data could not be completed.
 *
 * <p>This is deliberately different from an empty result: an empty {@code Optional} or an
 * empty list means that the lookup finished and nothing matched. A {@code DataAccessException}
 * means the lookup or write did not finish, so the caller must not conclude that the data
 * is absent and must not assume that a write is visible.
 */
public class DataAccessException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public DataAccessException(String message) {
        super(message);
    }

    public DataAccessException(String message, Throwable cause) {
        super(message, cause);
    }
}
