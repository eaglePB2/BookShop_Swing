package bookshop.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import bookshop.db.BookStore;
import bookshop.db.Database;
import bookshop.db.TestDatabase;
import bookshop.model.BookInput;
import java.math.BigDecimal;
import java.sql.SQLException;
import javax.swing.JComboBox;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class BooksPanelTest {

    private static final int PRICE = 5;
    private static final int STOCK = 6;

    private Database database;
    private BookStore store;
    private BooksPanel panel;
    private FakePrompts prompts;
    private PageMessages page;

    @BeforeEach
    void setUp() throws SQLException {
        database = TestDatabase.fresh();
        TestDatabase.execute(database, "INSERT INTO category (name) VALUES ('Fiction'), ('Science')");
        store = new BookStore(database);
        prompts = new FakePrompts();
        panel = Swing.onEdt(() -> new BooksPanel(store));
        panel.prompts = prompts;
        page = PageMessages.watch(panel);
        reload();
    }

    private void reload() {
        Swing.onEdt(panel::reload);
        Swing.settle(panel);
    }

    private int seed(String isbn, String title, String price, int stock) throws SQLException {
        return store.add(new BookInput(isbn, title, "Siti Example", store.categories().get(0).id(), 2001,
                new BigDecimal(price), stock));
    }

    private void fillForm(String isbn, String title, String price) {
        Swing.type(panel, "isbn", isbn);
        Swing.type(panel, "title", title);
        Swing.type(panel, "author", "Aiman Test");
        Swing.type(panel, "year", "2010");
        Swing.type(panel, "price", price);
    }

    private String dbRows() throws SQLException {
        return TestDatabase.query(database,
                "SELECT string_agg(isbn || '|' || title || '|' || price || '|' || stock || '|' || active, ';' "
                        + "ORDER BY id) FROM book");
    }

    @Test
    void startsInAddModeWithRemoveDisabled() {
        assertEquals("Adding a new book", Swing.onEdt(() -> Swing.find(panel, "mode",
                javax.swing.JLabel.class).getText()));
        assertFalse(Swing.enabled(panel, "remove"));
        assertEquals(2, Swing.onEdt(() -> Swing.find(panel, "category", JComboBox.class).getItemCount()));
    }

    @Test
    void addSavesAndSelectsTheNewRow() throws SQLException {
        fillForm("978-1-111", "Moon Tales", "1234.50");
        Swing.click(panel, "save");

        assertEquals("9781111|Moon Tales|1234.50|0|true", dbRows());
        assertEquals(1, Swing.rows(panel));
        assertEquals(0, (int) Swing.onEdt(() -> Swing.find(panel, "table", javax.swing.JTable.class)
                .getSelectedRow()));
        assertEquals("Editing book 9781111 - Moon Tales", Swing.onEdt(() -> Swing.find(panel, "mode",
                javax.swing.JLabel.class).getText()));
        assertTrue(Swing.enabled(panel, "remove"));
    }

    @Test
    void selectingARowFillsTheFormAndSaveUpdatesIt() throws SQLException {
        seed("9780000000001", "Moon Tales", "25.90", 3);
        reload();

        Swing.selectRow(panel, 0);
        assertEquals("Moon Tales", Swing.text(panel, "title"));
        assertEquals("25.90", Swing.text(panel, "price"));
        assertEquals("3", Swing.text(panel, "stock"));

        Swing.type(panel, "title", "Moon Tales II");
        Swing.type(panel, "stock", "9");
        Swing.click(panel, "save");

        assertEquals("9780000000001|Moon Tales II|25.90|9|true", dbRows());
        assertEquals("Moon Tales II", Swing.cell(panel, 0, 1));
        assertEquals(0, (int) Swing.onEdt(() -> Swing.find(panel, "table", javax.swing.JTable.class)
                .getSelectedRow()));
    }

    @Test
    void newClearsTheFormAndTheSelection() throws SQLException {
        seed("9780000000001", "Moon Tales", "25.90", 3);
        reload();
        Swing.selectRow(panel, 0);

        Swing.click(panel, "new");

        assertEquals("", Swing.text(panel, "title"));
        assertEquals("0", Swing.text(panel, "stock"));
        assertEquals("Adding a new book", Swing.onEdt(() -> Swing.find(panel, "mode",
                javax.swing.JLabel.class).getText()));
        assertFalse(Swing.enabled(panel, "remove"));
        assertEquals(-1, (int) Swing.onEdt(() -> Swing.find(panel, "table", javax.swing.JTable.class)
                .getSelectedRow()));
    }

    @Test
    void removeAsksByNameAndOnlyActsOnYes() throws SQLException {
        seed("9780000000001", "Moon Tales", "25.90", 3);
        reload();
        Swing.selectRow(panel, 0);

        prompts.answer = false;
        Swing.click(panel, "remove");
        assertTrue(prompts.questions.get(0).contains("Moon Tales"));
        assertTrue(prompts.questions.get(0).contains("9780000000001"));
        assertEquals("9780000000001|Moon Tales|25.90|3|true", dbRows());

        prompts.answer = true;
        Swing.click(panel, "remove");
        assertEquals("9780000000001|Moon Tales|25.90|3|false", dbRows());
        assertEquals(0, Swing.rows(panel));
        assertEquals("", Swing.text(panel, "title"));
        assertFalse(Swing.enabled(panel, "remove"));
    }

    @Test
    void validationErrorKeepsWhatWasTyped() throws SQLException {
        fillForm("978-1-111", "Moon Tales", "1.234");
        Swing.click(panel, "save");

        assertEquals(1, page.log.size());
        assertTrue(page.log.get(0).contains("Price"));
        assertTrue(page.marked("price"));
        assertTrue(prompts.problems.isEmpty());
        assertEquals("1.234", Swing.text(panel, "price"));
        assertEquals("978-1-111", Swing.text(panel, "isbn"));
        assertEquals(null, dbRows());
    }

    @Test
    void duplicateActiveIsbnIsRefusedWithMessage() throws SQLException {
        seed("9781111", "Moon Tales", "25.90", 3);
        fillForm("978-1-111", "Other", "10");
        Swing.click(panel, "save");

        assertEquals(1, page.log.size());
        assertTrue(page.log.get(0).contains("9781111"));
        assertTrue(page.marked("isbn"));
        assertTrue(prompts.problems.isEmpty());
        assertTrue(prompts.questions.isEmpty());
        assertEquals("9781111|Moon Tales|25.90|3|true", dbRows());
    }

    @Test
    void removedIsbnOffersRestoreAndYesOverwritesTheOldValues() throws SQLException {
        store.deactivate(seed("9781111", "Moon Tales", "25.90", 3));
        reload();
        fillForm("9781111", "Reprint", "10");

        Swing.click(panel, "save");

        assertEquals(1, prompts.questions.size());
        assertTrue(prompts.questions.get(0).contains("Moon Tales"));
        assertEquals("9781111|Reprint|10.00|0|true", dbRows());
        assertEquals("Reprint", Swing.cell(panel, 0, 1));
    }

    @Test
    void decliningTheRestoreChangesNothing() throws SQLException {
        store.deactivate(seed("9781111", "Moon Tales", "25.90", 3));
        reload();
        fillForm("9781111", "Reprint", "10");
        prompts.answer = false;

        Swing.click(panel, "save");

        assertEquals(1, prompts.questions.size());
        assertEquals("9781111|Moon Tales|25.90|3|false", dbRows());
        assertEquals(0, Swing.rows(panel));
        assertEquals("Reprint", Swing.text(panel, "title"));
    }

    @Test
    void searchFiltersAndClearListsEverything() throws SQLException {
        seed("9780000000001", "Moon Tales", "25.90", 3);
        seed("9780000000002", "Sun Stories", "10.00", 3);
        reload();

        Swing.search(panel, "sun");
        assertEquals(1, Swing.rows(panel));
        assertEquals("Sun Stories", Swing.cell(panel, 0, 1));

        Swing.click(panel, "clear");
        assertEquals(2, Swing.rows(panel));
        assertEquals("", Swing.text(panel, "search"));
    }

    @Test
    void priceAndStockSortAsNumbers() throws SQLException {
        seed("9780000000001", "A", "9.50", 100);
        seed("9780000000002", "B", "100.00", 5);
        seed("9780000000003", "C", "25.00", 40);
        reload();

        Swing.sortBy(panel, PRICE, 1);
        assertEquals(new BigDecimal("9.50"), Swing.cell(panel, 0, PRICE));
        assertEquals(new BigDecimal("100.00"), Swing.cell(panel, 2, PRICE));

        Swing.sortBy(panel, STOCK, 1);
        assertEquals(5, Swing.cell(panel, 0, STOCK));
        assertEquals(100, Swing.cell(panel, 2, STOCK));
    }

    @Test
    void exponentPriceIsRefused() throws SQLException {
        fillForm("978-1-111", "Moon Tales", "1e1");
        Swing.click(panel, "save");

        assertTrue(page.log.get(0).contains("Price"));
        assertTrue(page.marked("price"));
        assertTrue(prompts.problems.isEmpty());
        assertEquals(null, dbRows());
    }

    @Test
    void editingToARemovedBooksIsbnSaysSoAndOffersNoRestore() throws SQLException {
        store.deactivate(seed("9781111", "Moon Tales", "25.90", 3));
        seed("9782222", "Sun Stories", "10.00", 4);
        reload();
        Swing.selectRow(panel, 0);
        Swing.type(panel, "isbn", "9781111");

        Swing.click(panel, "save");

        assertTrue(prompts.questions.isEmpty());
        assertTrue(page.log.get(0).contains("9781111"));
        assertTrue(page.log.get(0).contains("Moon Tales"));
        assertTrue(page.marked("isbn"));
        assertTrue(prompts.problems.isEmpty());
        assertEquals("9781111", Swing.text(panel, "isbn"));
        assertEquals("9781111|Moon Tales|25.90|3|false;9782222|Sun Stories|10.00|4|true", dbRows());
    }

    private void openFirstRowThenChangeStockElsewhere() throws SQLException {
        seed("9780000000001", "Moon Tales", "25.90", 3);
        reload();
        Swing.selectRow(panel, 0);
        TestDatabase.execute(database, "UPDATE book SET stock = 7");
    }

    @Test
    void untouchedStockDoesNotOverwriteAChangeMadeElsewhere() throws SQLException {
        openFirstRowThenChangeStockElsewhere();
        Swing.type(panel, "title", "Moon Tales II");

        Swing.click(panel, "save");

        assertEquals("9780000000001|Moon Tales II|25.90|7|true", dbRows());
        assertTrue(prompts.problems.isEmpty());
        assertEquals(7, Swing.cell(panel, 0, STOCK));
        assertEquals("7", Swing.text(panel, "stock"));
    }

    @Test
    void editedStockAfterAChangeElsewhereSavesNothingAndShowsTheCurrentStock() throws SQLException {
        openFirstRowThenChangeStockElsewhere();
        Swing.type(panel, "title", "Moon Tales II");
        Swing.type(panel, "stock", "9");

        Swing.click(panel, "save");

        assertEquals("9780000000001|Moon Tales|25.90|7|true", dbRows());
        assertEquals(1, prompts.problems.size());
        assertTrue(prompts.problems.get(0).contains("7"));
        assertEquals("7", Swing.text(panel, "stock"));
        assertEquals("Moon Tales II", Swing.text(panel, "title"));
        assertEquals(7, Swing.cell(panel, 0, STOCK));

        Swing.click(panel, "save");
        assertEquals("9780000000001|Moon Tales II|25.90|7|true", dbRows());
    }
}
