package bookshop.db;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.sql.SQLException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SchemaTest {

    private static final String INSERT_BOOK =
            "INSERT INTO book (isbn, title, author, category_id, publish_year, price, stock) "
                    + "SELECT '%s', 'T', 'A', id, 2000, 1.00, %d FROM category";

    private Database database;

    @BeforeEach
    void setUp() throws SQLException {
        database = TestDatabase.fresh();
        TestDatabase.execute(database, "INSERT INTO category (name) VALUES ('Fiction')");
    }

    @Test
    void applyingTwiceKeepsData() throws SQLException {
        database.applySchema();

        assertEquals("1", TestDatabase.query(database, "SELECT count(*) FROM category"));
        assertEquals("6", TestDatabase.query(database,
                "SELECT count(*) FROM information_schema.tables WHERE table_schema = 'public'"));
    }

    @Test
    void rejectsDuplicateIsbn() throws SQLException {
        TestDatabase.execute(database, INSERT_BOOK.formatted("123", 1));

        assertState("23505", INSERT_BOOK.formatted("123", 1));
    }

    @Test
    void rejectsNegativeStock() {
        assertState("23514", INSERT_BOOK.formatted("123", -1));
    }

    private void assertState(String state, String sql) {
        SQLException error = assertThrows(SQLException.class, () -> TestDatabase.execute(database, sql));
        assertEquals(state, error.getSQLState());
    }
}
