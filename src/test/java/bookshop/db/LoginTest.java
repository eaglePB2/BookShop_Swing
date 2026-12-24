package bookshop.db;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import bookshop.model.Staff;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;

class LoginTest {

    private static final char[] RIGHT = "correct horse".toCharArray();
    private static final char[] WRONG = "battery staple".toCharArray();

    @Test
    void hashIsSaltedAndOnlyAcceptsTheRightPassword() {
        String hash = Passwords.hash(RIGHT);

        assertTrue(Passwords.matches(RIGHT, hash));
        assertFalse(Passwords.matches(WRONG, hash));
        assertNotEquals(hash, Passwords.hash(RIGHT));
        assertTrue(hash.startsWith("600000:"));
    }

    @Test
    void firstAccountCanLogInAndOthersCannot() throws SQLException {
        StaffStore store = new StaffStore(TestDatabase.fresh());
        assertFalse(store.hasStaff());

        Staff created = store.createFirst("clerk", RIGHT);

        assertTrue(store.hasStaff());
        assertEquals(Optional.of(created), store.login("clerk", RIGHT));
        assertEquals(Optional.empty(), store.login("clerk", WRONG));
        assertEquals(Optional.empty(), store.login("nobody", RIGHT));
        assertThrows(IllegalStateException.class, () -> store.createFirst("second", RIGHT));
    }

    @Test
    void concurrentFirstAccountsGiveExactlyOne() throws Exception {
        Database database = TestDatabase.fresh();
        slowDownStaffInserts(database);
        StaffStore store = new StaffStore(database);
        List<Callable<Staff>> calls = List.of(
                () -> store.createFirst("one", RIGHT), () -> store.createFirst("two", RIGHT));

        int created = 0;
        try (ExecutorService threads = Executors.newFixedThreadPool(2)) {
            for (Future<Staff> call : threads.invokeAll(calls)) {
                created += succeeded(call) ? 1 : 0;
            }
        }

        assertEquals("1", TestDatabase.query(database, "SELECT count(*) FROM staff"));
        assertEquals(1, created);
    }

    /** Holds each insert open long enough that the two calls are certain to overlap. */
    private static void slowDownStaffInserts(Database database) throws SQLException {
        TestDatabase.execute(database, "CREATE FUNCTION slow() RETURNS trigger LANGUAGE plpgsql "
                + "AS 'BEGIN PERFORM pg_sleep(1); RETURN NEW; END'");
        TestDatabase.execute(database,
                "CREATE TRIGGER slow BEFORE INSERT ON staff FOR EACH ROW EXECUTE FUNCTION slow()");
    }

    private static boolean succeeded(Future<Staff> call) throws InterruptedException {
        try {
            call.get();
            return true;
        } catch (ExecutionException e) {
            assertTrue(e.getCause() instanceof StaffStore.AccountExistsException, e.getCause().toString());
            return false;
        }
    }
}
