package bookshop.db;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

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
}
