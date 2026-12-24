package bookshop.db;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import bookshop.model.Customer;
import bookshop.model.CustomerInput;
import bookshop.model.ValidationException;
import java.sql.SQLException;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CustomerStoreTest {

    private Database database;
    private CustomerStore store;

    @BeforeEach
    void setUp() throws SQLException {
        database = TestDatabase.fresh();
        store = new CustomerStore(database);
    }

    private int add(String name, String phone) throws SQLException {
        return store.add(new CustomerInput(name, phone, ""));
    }

    private List<String> names(String text) throws SQLException {
        return store.search(text).stream().map(Customer::name).toList();
    }

    @Test
    void addThenSearchReturnsAllFields() throws SQLException {
        int id = store.add(new CustomerInput(" Aiman Test ", "012-3456", "likes maps\nand atlases"));

        assertEquals(List.of(new Customer(id, "Aiman Test", "012-3456", "likes maps\nand atlases")),
                store.search(""));
    }

    @Test
    void searchMatchesNamePhoneAndExactId() throws SQLException {
        int aiman = add("Aiman Test", "03-5555");
        int siti = add("Siti Example", "03-6666");

        assertEquals(List.of("Siti Example"), names("SITI"));
        assertEquals(List.of("Siti Example"), names("3-66"));
        assertEquals(List.of("Aiman Test"), names(String.valueOf(aiman)));
        assertEquals(List.of("Siti Example"), names(" " + siti + " "));
        assertEquals(List.of("Aiman Test", "Siti Example"), names(""));
        assertEquals(List.of(), names("9999"));
    }

    @Test
    void specialCharactersAreLiteralText() throws SQLException {
        add("100% Real", "1");
        add("a_b", "2");
        add("back\\slash", "3");
        add("Plain", "4");

        assertEquals(List.of("100% Real"), names("%"));
        assertEquals(List.of("a_b"), names("_"));
        assertEquals(List.of("back\\slash"), names("\\"));
    }

    @Test
    void updateAndDeactivate() throws SQLException {
        int id = add("Aiman Test", "012");

        store.update(id, new CustomerInput("Aiman Changed", "013", "note"));
        assertEquals(List.of(new Customer(id, "Aiman Changed", "013", "note")), store.search(""));

        store.deactivate(id);
        assertEquals(List.of(), store.search(""));
        assertEquals("1", TestDatabase.query(database, "SELECT count(*) FROM customer"));
    }

    @Test
    void changingAMissingOrRemovedCustomerFails() throws SQLException {
        int id = add("Aiman Test", "012");
        store.deactivate(id);

        assertThrows(RecordNotFoundException.class, () -> store.deactivate(id));
        assertThrows(RecordNotFoundException.class, () -> store.deactivate(9999));
        assertThrows(RecordNotFoundException.class, () -> store.update(id, new CustomerInput("x", "", "")));
        assertThrows(RecordNotFoundException.class, () -> store.update(9999, new CustomerInput("x", "", "")));
    }

    @Test
    void blankNameIsRefused() {
        assertEquals("name", assertThrows(ValidationException.class,
                () -> new CustomerInput("  ", "1", "")).field());
    }

    // ---- phone search

    private void numbers() throws SQLException {
        add("Aiman Test", "+60 123456789");
        add("Siti Example", "+65 91234567");
        add("Old Format", "012-345 6789");
        add("Other Old", "call after 5");
        add("Zed Plain", "");
    }

    @Test
    void aNumberIsFoundHoweverItIsTyped() throws SQLException {
        numbers();
        // Without a country the number is looked for in every customer, old values by their digits.
        for (String typed : List.of("012-345 6789", "123456789", "0123456789", "56789", " 012 345 6789 ")) {
            assertEquals(List.of("Aiman Test", "Old Format"), names(typed), typed);
        }
        // With a country only that country's stored numbers are looked at.
        for (String typed : List.of("+60 12-345 6789", "+60123456789", "+60 123456789", "+60 56789", "+60 0123456789")) {
            assertEquals(List.of("Aiman Test"), names(typed), typed);
        }
        assertEquals(List.of("Siti Example"), names("+65 9123"));
        assertEquals(List.of("Siti Example"), names("91234567"));
    }

    @Test
    void aCountryCodeSearchOnlyFindsThatCountry() throws SQLException {
        numbers();

        assertEquals(List.of("Aiman Test"), names("+60"));
        assertEquals(List.of("Siti Example"), names("+65"));
        assertEquals(List.of(), names("+44 123456789"));
        assertEquals(List.of(), names("+99 123456789"));
    }

    @Test
    void zeroAndDashDoNotMatchEveryone() throws SQLException {
        numbers();

        // The "+60" in a stored number is not text to search; only the number itself is.
        assertEquals(List.of("Old Format"), names("0"));
        assertEquals(List.of("Old Format"), names("-"));
        assertEquals(List.of(), names("0 -"));
        assertEquals(List.of(), names("6 0"));
    }

    @Test
    void oldFreeTextStaysFindableAsTypedAndByItsDigits() throws SQLException {
        numbers();
        add("Paren Old", "(03) 5555-1212");

        assertEquals(List.of("Other Old"), names("after"));
        assertEquals(List.of("Other Old"), names("AFTER 5"));
        assertEquals(List.of("Paren Old"), names("(03) 5555"));
        assertEquals(List.of("Paren Old"), names("035555 1212"));
        assertEquals(List.of("Paren Old"), names("0355551212"));
    }

    @Test
    void lettersAndIdsSearchAsBefore() throws SQLException {
        numbers();

        assertEquals(List.of("Siti Example"), names("siti"));
        assertEquals(List.of(), names("siti 9123"));
        assertEquals(List.of(), names("a1"));
        assertTrue(names("5").contains("Zed Plain"), "ID 5 is found");
        assertTrue(names(" 5 ").contains("Zed Plain"), "ID 5 is found");
    }
}
