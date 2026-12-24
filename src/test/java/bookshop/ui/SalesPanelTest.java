package bookshop.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import bookshop.db.TestDatabase;
import java.sql.SQLException;
import java.util.List;
import javax.swing.JComboBox;
import javax.swing.JTable;
import javax.swing.JTabbedPane;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SalesPanelTest {

    private static final String A = "9780000000011";
    private static final String B = "9780000000028";

    private SalesFixture fixture;
    private FakePrompts prompts;
    private SalesPanel panel;

    @BeforeEach
    void setUp() throws SQLException {
        fixture = new SalesFixture();
        prompts = new FakePrompts();
        panel = fixture.panel(prompts);
        Swing.onEdt(panel::reload);
        Swing.settle(panel);
    }

    private void chooseCustomer() {
        Swing.type(panel, "customerFilter", "Aiman");
    }

    private void add(String isbn, String quantity) {
        Swing.type(panel, "bookFilter", isbn);
        Swing.type(panel, "quantity", quantity);
        Swing.click(panel, "addLine");
    }

    private int lineCount() {
        return Swing.rows(panel, "lines");
    }

    private String stocks() throws SQLException {
        return fixture.query("SELECT string_agg(stock::text, '|' ORDER BY id) FROM book");
    }

    private void makeSale() {
        chooseCustomer();
        add(A, "2");
        add(B, "1");
        Swing.click(panel, "saveSale");
    }

    @Test
    void completingASaleStoresItClearsTheFormAndSelectsTheNewSale() throws SQLException {
        makeSale();

        assertEquals(List.of(), prompts.problems);
        assertEquals(List.of(), prompts.errors);
        assertEquals("3|4", stocks());
        assertEquals(0, lineCount());
        assertEquals("1", Swing.text(panel, "quantity"));
        assertEquals(-1, Swing.onEdt(() -> Swing.find(panel, "customerPicker", JComboBox.class).getSelectedIndex()));
        assertEquals("Total: RM 0.00", Swing.onEdt(() -> Swing.find(panel, "total", javax.swing.JLabel.class).getText()));
        assertEquals(1, Swing.rows(panel));
        assertEquals(0, Swing.onEdt(() -> Swing.find(panel, "table", JTable.class).getSelectedRow()));
        assertEquals("Book A x2, Book B x1", Swing.cell(panel, 0, 4));
        assertEquals(new java.math.BigDecimal("24.00"), Swing.cell(panel, 0, 5));
        assertEquals("Aiman Test", Swing.cell(panel, 0, 2));
        assertEquals("Active", Swing.cell(panel, 0, 6));
        assertEquals("tester", fixture.query("SELECT username FROM staff WHERE id = (SELECT staff_id FROM sale)"));
    }

    @Test
    void addingTheSameBookAgainAddsToItsQuantity() {
        add(A, "2");
        add(A, "1");

        assertEquals(1, lineCount());
        assertEquals(3, Swing.cell(panel, "lines", 0, 2));
        assertEquals("Total: RM 31.50", Swing.onEdt(() -> Swing.find(panel, "total", javax.swing.JLabel.class).getText()));
    }

    @Test
    void badQuantitiesAreRefusedAndNothingIsAdded() {
        for (String bad : List.of("0", "-1", "abc", "1.5", "", "6")) {
            add(A, bad);
        }
        assertEquals(6, prompts.problems.size(), prompts.problems.toString());
        assertTrue(prompts.problems.get(5).contains("Book A") && prompts.problems.get(5).contains("5"));
        assertEquals(0, lineCount());

        add(A, "3");
        add(A, "3");
        assertEquals(7, prompts.problems.size());
        assertTrue(prompts.problems.get(6).contains("3 already in the list"), prompts.problems.get(6));
        assertEquals(3, Swing.cell(panel, "lines", 0, 2));
    }

    @Test
    void savingNeedsACustomerAndALine() {
        Swing.click(panel, "saveSale");
        chooseCustomer();
        Swing.click(panel, "saveSale");

        assertEquals(2, prompts.problems.size());
        assertEquals(0, Swing.rows(panel));
    }

    @Test
    void aFailedSaveKeepsTheLinesRefreshesThemAndStoresNothing() throws SQLException {
        chooseCustomer();
        add(A, "1");
        add(B, "2");
        TestDatabase.execute(fixture.database, "UPDATE book SET price = 11.00 WHERE isbn = '" + A + "'");
        Swing.click(panel, "saveSale");

        assertEquals(2, lineCount());
        assertEquals(new java.math.BigDecimal("11.00"), Swing.cell(panel, "lines", 0, 3));
        assertEquals("price changed", Swing.cell(panel, "lines", 0, 5));
        assertEquals(1, prompts.problems.size());
        assertTrue(prompts.problems.get(0).contains("price changed to RM 11.00"), prompts.problems.get(0));
        assertEquals("0", fixture.query("SELECT count(*) FROM sale"));
        assertEquals("5|5", stocks());

        TestDatabase.execute(fixture.database, "UPDATE book SET stock = 1 WHERE isbn = '" + B + "'");
        Swing.click(panel, "saveSale");
        assertEquals("only 1 left", Swing.cell(panel, "lines", 1, 5));
        // A flagged line blocks Save without asking the database.
        Swing.click(panel, "saveSale");
        assertEquals(3, prompts.problems.size());
        assertEquals("0", fixture.query("SELECT count(*) FROM sale"));
    }

    @Test
    void voidingAskedFirstReturnsStockAndKeepsTheRowMarkedVoided() throws SQLException {
        assertFalse(Swing.enabled(panel, "void"));
        makeSale();
        assertTrue(Swing.enabled(panel, "void"));
        prompts.problems.clear();

        Swing.click(panel, "void");

        assertEquals(1, prompts.questions.size());
        assertTrue(prompts.questions.get(0).contains("sale 1") && prompts.questions.get(0).contains("Aiman Test")
                && prompts.questions.get(0).contains("RM 24.00"), prompts.questions.get(0));
        assertEquals("5|5", stocks());
        assertEquals(1, Swing.rows(panel));
        assertEquals("VOIDED", Swing.cell(panel, 0, 6));
        assertFalse(Swing.enabled(panel, "void"));
        assertEquals(List.of(), prompts.problems);
    }

    @Test
    void decliningTheVoidChangesNothing() throws SQLException {
        makeSale();
        prompts.answer = false;
        Swing.click(panel, "void");

        assertEquals("3|4", stocks());
        assertEquals("Active", Swing.cell(panel, 0, 6));
    }

    @Test
    void voidingASaleVoidedElsewhereSaysSo() throws SQLException {
        makeSale();
        fixture.sales.voidSale(1);
        prompts.problems.clear();
        Swing.click(panel, "void");

        assertEquals(1, prompts.problems.size());
        assertTrue(prompts.problems.get(0).contains("already voided"));
        assertEquals("5|5", stocks());
    }

    @Test
    void anUnfinishedSaleSurvivesATabChangeAndIsFlaggedIfItsBookIsRemoved() throws SQLException {
        BooksPanel books = Swing.onEdt(() -> new BooksPanel(fixture.books));
        books.prompts = prompts;
        JTabbedPane tabs = Swing.onEdt(() -> new MainTabs(panel, new CustomersPanel(fixture.customers), books));
        chooseCustomer();
        add(A, "2");

        Swing.onEdt(() -> tabs.setSelectedComponent(books));
        Swing.settle(books);
        Swing.onEdt(() -> tabs.setSelectedComponent(panel));
        Swing.settle(panel);
        assertEquals(1, lineCount());
        assertEquals(List.of(), prompts.problems);

        TestDatabase.execute(fixture.database, "UPDATE book SET active = false WHERE isbn = '" + A + "'");
        Swing.onEdt(() -> tabs.setSelectedComponent(books));
        Swing.settle(books);
        Swing.onEdt(() -> tabs.setSelectedComponent(panel));
        Swing.settle(panel);

        assertEquals(1, lineCount());
        assertEquals("no longer available", Swing.cell(panel, "lines", 0, 5));
        assertEquals(1, prompts.problems.size());
        assertTrue(prompts.problems.get(0).contains("Book A"));
        assertEquals(1, Swing.onEdt(() -> Swing.find(panel, "customerPicker", JComboBox.class).getSelectedIndex() + 1));
    }

    @Test
    void theBooksTabShowsTheStockLeftAfterASale() throws SQLException {
        BooksPanel books = Swing.onEdt(() -> new BooksPanel(fixture.books));
        JTabbedPane tabs = Swing.onEdt(() -> new MainTabs(panel, new CustomersPanel(fixture.customers), books));
        makeSale();

        Swing.onEdt(() -> tabs.setSelectedComponent(books));
        Swing.settle(books);

        assertEquals(3, Swing.cell(books, 0, 6));
        assertEquals(4, Swing.cell(books, 1, 6));
    }

    @Test
    void aRemovedCustomerIsClearedWithAMessage() throws SQLException {
        chooseCustomer();
        add(A, "1");
        TestDatabase.execute(fixture.database, "UPDATE customer SET active = false WHERE name = 'Aiman Test'");
        Swing.click(panel, "find");

        assertEquals(-1, Swing.onEdt(() -> Swing.find(panel, "customerPicker", JComboBox.class).getSelectedIndex()));
        assertEquals(1, prompts.problems.size());
        assertEquals(1, lineCount());
    }

    @Test
    void badSearchesAreExplainedNotSwallowed() {
        Swing.onEdt(() -> Swing.find(panel, "byDate", javax.swing.AbstractButton.class).setSelected(true));
        Swing.search(panel, "yesterday");

        assertEquals(1, prompts.problems.size());
        assertEquals(List.of(), prompts.errors);
    }
}
