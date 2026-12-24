package bookshop.db;

/** The row to change is gone or was already removed. */
public final class RecordNotFoundException extends RuntimeException {

    RecordNotFoundException(String noun) {
        super("That " + noun + " no longer exists or was already removed. Refresh the list.");
    }
}
