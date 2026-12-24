package bookshop.db;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import bookshop.model.Staff;
import java.sql.SQLException;
import java.util.Optional;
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
}
