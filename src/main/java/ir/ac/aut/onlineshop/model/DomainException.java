package ir.ac.aut.onlineshop.model;

/** A business-rule or authorization failure, intended to be displayed by the CLI. */
public final class DomainException extends RuntimeException {
    private static final long serialVersionUID = 1L;
    public DomainException(String message) {
        super(message);
    }
}
