package bookshop.model;

/** A value typed by the user is not acceptable. {@code field} is the name of the form field at fault. */
public final class ValidationException extends RuntimeException {

    private final String field;

    public ValidationException(String field, String message) {
        super(message);
        this.field = field;
    }

    public String field() {
        return field;
    }
}
