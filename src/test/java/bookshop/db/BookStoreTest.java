package bookshop.db;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import bookshop.model.Book;
import bookshop.model.BookDraft;
import bookshop.model.BookInput;
import bookshop.model.Category;
import bookshop.model.ValidationException;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class BookStoreTest {

    private Database database;
    private BookStore store;
    private Category fiction;

    @BeforeEach
    void setUp() throws SQLException {
        database = TestDatabase.fresh();
        TestDatabase.execute(database, "INSERT INTO category (name) VALUES ('Fiction'), ('Science')");
        store = new BookStore(database);
        fiction = store.categories().get(0);
    }

    private BookInput input(String isbn, String title, String author) {
        return new BookInput(isbn, title, author, fiction.id(), 2001, new BigDecimal("25.90"), 3);
    }

    private List<String> titles(String text) throws SQLException {
        return store.search(text).stream().map(Book::title).toList();
    }

    @Test
    void categoriesAreListedByName() throws SQLException {
        assertEquals(List.of("Fiction", "Science"), store.categories().stream().map(Category::name).toList());
    }

    @Test
    void addThenSearchReturnsAllFields() throws SQLException {
        int id = store.add(input("9780000000001", "Moon Tales", "Siti Example"));

        Book book = store.search("").get(0);

        assertEquals(new Book(id, "9780000000001", "Moon Tales", "Siti Example", fiction.id(), "Fiction",
                2001, new BigDecimal("25.90"), 3), book);
    }

    @Test
    void searchMatchesIsbnTitleAndAuthorIgnoringCase() throws SQLException {
        store.add(input("9780000000001", "Moon Tales", "Siti Example"));
        store.add(input("9780000000002", "Sun Stories", "Aiman Test"));

        assertEquals(List.of("Moon Tales"), titles("moon"));
        assertEquals(List.of("Sun Stories"), titles("AIMAN"));
        assertEquals(List.of("Sun Stories"), titles("0000002"));
        assertEquals(List.of("Sun Stories"), titles("978-0000-000002"));
        assertEquals(List.of("Moon Tales", "Sun Stories"), titles("   "));
        assertEquals(List.of(), titles("nothing here"));
    }

    @Test
    void percentUnderscoreAndBackslashAreLiteralText() throws SQLException {
        store.add(input("9780000000001", "100% Sure", "A. B"));
        store.add(input("9780000000002", "a_b", "C. D"));
        store.add(input("9780000000003", "back\\slash", "E. F"));
        store.add(input("9780000000004", "Plain", "G. H"));

        assertEquals(List.of("100% Sure"), titles("%"));
        assertEquals(List.of("a_b"), titles("_"));
        assertEquals(List.of("back\\slash"), titles("\\"));
    }

    @Test
    void searchOfOnlyDashesDoesNotMatchEveryIsbn() throws SQLException {
        store.add(input("9780000000001", "Plain", "G. H"));

        assertEquals(List.of(), titles("-"));
    }

    @Test
    void updateChangesTheRow() throws SQLException {
        int id = store.add(input("9780000000001", "Moon Tales", "Siti Example"));

        store.update(id, new BookInput("9780000000009", "New Title", "New Author", fiction.id(), 1999,
                new BigDecimal("5.00"), 0), 3);

        Book book = store.search("").get(0);
        assertEquals("9780000000009", book.isbn());
        assertEquals("New Title", book.title());
        assertEquals(new BigDecimal("5.00"), book.price());
        assertEquals(0, book.stock());
    }

    private int bookWithStockChangedElsewhere() throws SQLException {
        int id = store.add(input("9780000000001", "Moon Tales", "Siti Example"));
        TestDatabase.execute(database, "UPDATE book SET stock = 7");
        return id;
    }

    @Test
    void updateWithoutExpectedStockLeavesStockAlone() throws SQLException {
        int id = bookWithStockChangedElsewhere();

        store.update(id, input("9780000000001", "New Title", "Siti Example"), null);

        assertEquals("New Title|7", TestDatabase.query(database, "SELECT title || '|' || stock FROM book"));
    }

    @Test
    void updateRejectsAStaleExpectedStockAndChangesNothing() throws SQLException {
        int id = bookWithStockChangedElsewhere();

        BookStore.StockChangedException e = assertThrows(BookStore.StockChangedException.class,
                () -> store.update(id, input("9780000000001", "New Title", "Siti Example"), 3));

        assertEquals(7, e.current());
        assertEquals("Moon Tales|7", TestDatabase.query(database, "SELECT title || '|' || stock FROM book"));
    }

    @Test
    void updateWritesStockWhenTheExpectedValueStillHolds() throws SQLException {
        int id = bookWithStockChangedElsewhere();

        store.update(id, new BookInput("9780000000001", "Moon Tales", "Siti Example", fiction.id(), 2001,
                new BigDecimal("25.90"), 9), 7);

        assertEquals("9", TestDatabase.query(database, "SELECT stock FROM book"));
        assertThrows(RecordNotFoundException.class,
                () -> store.update(9999, input("9780000000005", "x", "y"), 3));
    }

    @Test
    void deactivateHidesTheBookAndKeepsTheRow() throws SQLException {
        int id = store.add(input("9780000000001", "Moon Tales", "Siti Example"));

        store.deactivate(id);

        assertEquals(List.of(), titles(""));
        assertEquals("1", TestDatabase.query(database, "SELECT count(*) FROM book"));
    }

    @Test
    void changingAMissingOrRemovedBookFails() throws SQLException {
        int id = store.add(input("9780000000001", "Moon Tales", "Siti Example"));
        store.deactivate(id);

        assertThrows(RecordNotFoundException.class, () -> store.deactivate(id));
        assertThrows(RecordNotFoundException.class, () -> store.deactivate(9999));
        assertThrows(RecordNotFoundException.class, () -> store.update(id, input("9780000000001", "x", "y"), null));
        assertThrows(RecordNotFoundException.class, () -> store.update(9999, input("9780000000005", "x", "y"), null));
    }

    @Test
    void duplicateOfAnActiveIsbnNamesTheIsbn() throws SQLException {
        store.add(input("9780000000001", "Moon Tales", "Siti Example"));

        BookStore.DuplicateIsbnException e = assertThrows(BookStore.DuplicateIsbnException.class,
                () -> store.add(input("9780000000001", "Other", "Someone")));

        assertEquals("A book with ISBN 9780000000001 already exists.", e.getMessage());
    }

    @Test
    void changingToAnotherBooksIsbnIsADuplicate() throws SQLException {
        store.add(input("9780000000001", "Moon Tales", "Siti Example"));
        int second = store.add(input("9780000000002", "Sun Stories", "Aiman Test"));

        assertThrows(BookStore.DuplicateIsbnException.class,
                () -> store.update(second, input("9780000000001", "Sun Stories", "Aiman Test"), null));
    }

    @Test
    void duplicateOfARemovedIsbnCanBeRestoredWithNewValues() throws SQLException {
        int id = store.add(input("9780000000001", "Moon Tales", "Siti Example"));
        store.deactivate(id);

        BookStore.RemovedIsbnException e = assertThrows(BookStore.RemovedIsbnException.class,
                () -> store.add(input("9780000000001", "Reprint", "Someone")));
        assertEquals(id, e.bookId());
        assertEquals("Moon Tales", e.title());

        BookInput fresh = new BookInput("9780000000001", "Reprint", "Someone", fiction.id(), 2020,
                new BigDecimal("9.50"), 7);
        assertEquals(id, store.restore(fresh));

        Book book = store.search("").get(0);
        assertEquals(id, book.id());
        assertEquals("Reprint", book.title());
        assertEquals(7, book.stock());
        assertEquals(1, store.search("").size());
    }

    @Test
    void restoreWithoutARemovedBookFails() throws SQLException {
        store.add(input("9780000000001", "Moon Tales", "Siti Example"));

        assertThrows(RecordNotFoundException.class, () -> store.restore(input("9780000000001", "x", "y")));
        assertThrows(RecordNotFoundException.class, () -> store.restore(input("9780000000077", "x", "y")));
    }

    // ---- validation (no database needed, but it lives with the book rules)

    private static BookDraft draft(String isbn, String title, String price, String year) {
        return new BookDraft(isbn, title, "Author", new Category(1, "Fiction"), year, price, "2");
    }

    private static String fieldOf(BookDraft draft) {
        return assertThrows(ValidationException.class, draft::validate).field();
    }

    @Test
    void validDraftStripsDashesAndKeepsMoney() {
        BookInput ok = draft("978-0 000-000001", "  Title ", "1234.50", "2001").validate();

        assertEquals("9780000000001", ok.isbn());
        assertEquals("Title", ok.title());
        assertEquals(new BigDecimal("1234.50"), ok.price());
        assertEquals(new BigDecimal("12.00"), draft("1", "T", "12", "1").validate().price());
    }

    @Test
    void blankStockMeansZero() {
        BookDraft draft = new BookDraft("1", "T", "A", new Category(1, "F"), "2000", "1", " ");

        assertEquals(0, draft.validate().stock());
    }

    @Test
    void invalidValuesNameTheFieldAtFault() {
        assertEquals("title", fieldOf(draft("1", "  ", "1", "2000")));
        assertEquals("isbn", fieldOf(draft("12x4", "T", "1", "2000")));
        assertEquals("isbn", fieldOf(draft("--", "T", "1", "2000")));
        assertEquals("price", fieldOf(draft("1", "T", "1.234", "2000")));
        assertEquals("price", fieldOf(draft("1", "T", "-1", "2000")));
        assertEquals("price", fieldOf(draft("1", "T", "abc", "2000")));
        assertEquals("price", fieldOf(draft("1", "T", "1e1", "2000")));
        assertEquals("price", fieldOf(draft("1", "T", "1E1", "2000")));
        assertEquals("price", fieldOf(draft("1", "T", "100000000", "2000")));
        assertEquals("year", fieldOf(draft("1", "T", "1", "0")));
        assertEquals("year", fieldOf(draft("1", "T", "1", "10000")));
        assertEquals("year", fieldOf(draft("1", "T", "1", "")));
        assertEquals("category", fieldOf(new BookDraft("1", "T", "A", null, "2000", "1", "1")));
        assertEquals("stock", fieldOf(new BookDraft("1", "T", "A", new Category(1, "F"), "2000", "1", "-1")));
        assertFalse(assertThrows(ValidationException.class, () -> draft("1", "", "1", "1").validate())
                .getMessage().isBlank());
    }
}
