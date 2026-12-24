package bookshop.export;

/** The CSV could not be saved; the message is plain language for the user. */
public final class CsvWriteException extends RuntimeException {

    public CsvWriteException(String message, Throwable cause) {
        super(message, cause);
    }
}
