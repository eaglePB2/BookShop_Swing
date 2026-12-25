package bookshop.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import bookshop.db.TestDatabase;
import java.sql.SQLException;
import bookshop.model.CustomerInput;
import java.math.BigDecimal;
import java.util.List;
import javax.swing.JComboBox;
import javax.swing.JTable;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SalesPanelTest {

    private static final String A = "9780000000011";
    private static final String B = "9780000000028";

    private SalesFixture fixture;
    private FakePrompts prompts;
    private SalesPanel panel;
    private PageMessages page;

    @BeforeEach
    void setUp() throws SQLException {
        fixture = new SalesFixture();
        prompts = new FakePrompts();
        panel = fixture.panel(prompts);
        page = PageMessages.watch(panel);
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
        assertEquals(6, page.log.size(), page.log.toString());
        assertTrue(page.log.get(5).contains("Book A") && page.log.get(5).contains("5"));
        assertTrue(page.marked("quantity"));
        assertEquals(0, lineCount());

        add(A, "3");
        add(A, "3");
        assertEquals(7, page.log.size());
        assertTrue(page.log.get(6).contains("3 already in the list"), page.log.get(6));
        assertTrue(page.marked("quantity"));
        assertTrue(prompts.problems.isEmpty());
        assertEquals(3, Swing.cell(panel, "lines", 0, 2));
    }

    @Test
    void savingNeedsACustomerAndALine() {
        Swing.click(panel, "saveSale");
        chooseCustomer();
        Swing.click(panel, "saveSale");

        assertEquals(2, page.log.size());
        assertTrue(page.marked("bookFilter"));
        assertTrue(prompts.problems.isEmpty());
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
        assertEquals(2, prompts.problems.size());
        assertEquals(1, page.log.size());
        assertTrue(page.marked("lines"));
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
        JTabbedPane tabs = Swing.onEdt(() -> new MainTabs(panel, new CustomersPanel(fixture.customers), books,
                new ReportsPanel(new bookshop.db.ReportStore(fixture.database), fixture.books, fixture.customers)));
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
        JTabbedPane tabs = Swing.onEdt(() -> new MainTabs(panel, new CustomersPanel(fixture.customers), books,
                new ReportsPanel(new bookshop.db.ReportStore(fixture.database), fixture.books, fixture.customers)));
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

        assertEquals(1, page.log.size());
        assertTrue(page.marked("search"));
        assertTrue(prompts.problems.isEmpty());
        assertEquals(List.of(), prompts.errors);
    }

    @Test
    void theDateSearchTakesShortDaysAndRefusesTheRest() {
        useDateSearch();
        for (String ok : new String[] {"1/12/2026", "01/12/2026"}) {
            Swing.search(panel, ok);
        }
        assertEquals(List.of(), prompts.problems);
        assertEquals(List.of(), page.log);
        for (String bad : new String[] {"1/12/26", "001/12/2026", "31/2/2026"}) {
            Swing.search(panel, bad);
        }
        assertEquals(3, page.log.size());
        assertTrue(page.log.get(2).contains("dd/MM/yyyy"));
        assertTrue(page.marked("search"));
        assertTrue(prompts.problems.isEmpty());
    }

    // ---- QA-BS-P3-01: a bad search text must not stop the refresh or hide a save refusal

    private void useDateSearch() {
        Swing.onEdt(() -> Swing.find(panel, "byDate", javax.swing.AbstractButton.class).setSelected(true));
    }

    private int customerChoices() {
        Swing.type(panel, "customerFilter", "");
        return Swing.onEdt(() -> Swing.find(panel, "customerPicker", JComboBox.class).getItemCount());
    }

    @Test
    void aRefusedSaveIsExplainedAndRefreshedEvenWhenTheSearchBoxHoldsABadDate() throws Exception {
        fixture.sales.save(1, fixture.staff.id(), List.of(new bookshop.model.SaleLineInput(
                fixture.bookB, 1, new BigDecimal("3.00"))));
        Swing.click(panel, "find");
        chooseCustomer();
        add(A, "1");
        useDateSearch();
        Swing.type(panel, "search", "yesterday");
        fixture.customers.add(new CustomerInput("Zed New", "+60 1234569", ""));
        TestDatabase.execute(fixture.database, "UPDATE book SET price = 11.00 WHERE isbn = '" + A + "'");

        Swing.click(panel, "saveSale");

        assertEquals(1, prompts.problems.size(), prompts.problems.toString());
        assertTrue(prompts.problems.get(0).contains("price changed to RM 11.00"), prompts.problems.get(0));
        assertTrue(prompts.problems.get(0).contains("Nothing was saved"), prompts.problems.get(0));
        assertTrue(page.log.isEmpty(), "the search text was not asked for, so it is not explained");
        assertEquals(new BigDecimal("11.00"), Swing.cell(panel, "lines", 0, 3));
        assertEquals(3, customerChoices());
        assertEquals(1, Swing.rows(panel));
        assertEquals("1", fixture.query("SELECT count(*) FROM sale"));
    }

    @Test
    void aBadSearchIsExplainedWhenAskedAndNotRepeatedByTabChanges() throws Exception {
        BooksPanel books = Swing.onEdt(() -> new BooksPanel(fixture.books));
        books.prompts = prompts;
        JTabbedPane tabs = Swing.onEdt(() -> new MainTabs(panel, new CustomersPanel(fixture.customers), books,
                new ReportsPanel(new bookshop.db.ReportStore(fixture.database), fixture.books, fixture.customers)));
        useDateSearch();
        Swing.search(panel, "yesterday");
        assertEquals(1, page.log.size());
        assertTrue(page.log.get(0).contains("dd/MM/yyyy"), page.log.get(0));
        assertTrue(page.marked("search"));
        assertTrue(prompts.problems.isEmpty());

        fixture.customers.add(new CustomerInput("Zed New", "+60 1234569", ""));
        for (int i = 0; i < 2; i++) {
            Swing.onEdt(() -> tabs.setSelectedComponent(books));
            Swing.settle(books);
            Swing.onEdt(() -> tabs.setSelectedComponent(panel));
            Swing.settle(panel);
        }

        assertEquals(1, page.log.size(), page.log.toString());
        assertTrue(page.marked("search"), "tab changes do not remove the message");
        assertTrue(prompts.problems.isEmpty());
        assertEquals(3, customerChoices());
        Swing.click(panel, "find");
        assertEquals(2, page.log.size());
    }

    // ---- QA-BS-P3-02: a price change is always reported, also on a line short of stock

    @Test
    void aLineShortOfStockAndRepricedReportsBothAndIsSavedAtTheNewPriceOnceFixed() throws Exception {
        chooseCustomer();
        add(A, "3");
        TestDatabase.execute(fixture.database, "UPDATE book SET stock = 2, price = 11.00 WHERE isbn = '" + A + "'");
        Swing.click(panel, "saveSale");

        assertEquals(1, prompts.problems.size());
        assertTrue(prompts.problems.get(0).contains("Book A: only 2 left, price changed to RM 11.00."),
                prompts.problems.get(0));
        assertEquals("only 2 left; price changed", Swing.cell(panel, "lines", 0, 5));

        Swing.click(panel, "saveSale");
        assertEquals(1, prompts.problems.size());
        assertEquals(1, page.log.size());
        assertTrue(page.marked("lines"));
        assertEquals("0", fixture.query("SELECT count(*) FROM sale"));

        assertTrue(editQuantity(0, "2"));
        assertEquals("price changed", Swing.cell(panel, "lines", 0, 5));
        Swing.click(panel, "saveSale");

        assertEquals(1, prompts.problems.size(), prompts.problems.toString());
        assertEquals(1, page.log.size());
        assertEquals("11.00", fixture.query("SELECT unit_price FROM sale_item"));
        assertEquals("2", fixture.query("SELECT quantity FROM sale_item"));
    }

    // ---- quantity editing

    /** Types into the Qty cell of a line and commits it as Enter would; an invalid entry closes the editor. */
    private boolean editQuantity(int row, String typed) {
        return Swing.onEdt(() -> {
            JTable table = Swing.find(panel, "lines", JTable.class);
            assertTrue(table.editCellAt(row, 2));
            ((JTextField) table.getEditorComponent()).setText(typed);
            boolean ok = table.getCellEditor().stopCellEditing();
            if (!ok && table.getCellEditor() != null) {
                table.getCellEditor().cancelCellEditing();
            }
            return ok;
        });
    }

    private void startEditing(int row, String typed) {
        Swing.onEdt(() -> {
            JTable table = Swing.find(panel, "lines", JTable.class);
            assertTrue(table.editCellAt(row, 2));
            ((JTextField) table.getEditorComponent()).setText(typed);
        });
    }

    private boolean editing() {
        return Swing.onEdt(() -> Swing.find(panel, "lines", JTable.class).isEditing());
    }

    @Test
    void onlyTheQtyCellCanBeEdited() {
        add(A, "1");
        for (int column = 0; column < 6; column++) {
            int c = column;
            assertEquals(c == 2, Swing.onEdt(() -> Swing.find(panel, "lines", JTable.class).isCellEditable(0, c)));
        }
    }

    @Test
    void loweringABlockedLineToTheStockUnblocksItAndUpdatesTheTotals() throws Exception {
        chooseCustomer();
        add(A, "3");
        TestDatabase.execute(fixture.database, "UPDATE book SET stock = 2 WHERE isbn = '" + A + "'");
        Swing.click(panel, "find");
        assertEquals("only 2 left", Swing.cell(panel, "lines", 0, 5));
        prompts.problems.clear();

        assertTrue(editQuantity(0, " 2 "));

        assertEquals(2, Swing.cell(panel, "lines", 0, 2));
        assertEquals("", Swing.cell(panel, "lines", 0, 5));
        assertEquals(new BigDecimal("21.00"), Swing.cell(panel, "lines", 0, 4));
        assertEquals("Total: RM 21.00", Swing.onEdt(() -> Swing.find(panel, "total", javax.swing.JLabel.class).getText()));
        Swing.click(panel, "saveSale");
        assertEquals(List.of(), prompts.problems);
        assertEquals(List.of(), page.log);
        assertEquals("1", fixture.query("SELECT count(*) FROM sale"));
    }

    @Test
    void anInvalidQuantityIsRefusedWithTheBookAndStockAndTheOldValueStays() {
        add(A, "3");
        for (String bad : List.of("", "abc", "0", "-1", "1.5", "6")) {
            assertFalse(editQuantity(0, bad), bad);
        }

        assertEquals(6, page.log.size(), page.log.toString());
        for (String message : page.log) {
            assertTrue(message.contains("Book A") && message.contains("5"), message);
        }
        assertTrue(page.marked("lines"));
        assertTrue(prompts.problems.isEmpty());
        assertEquals(3, Swing.cell(panel, "lines", 0, 2));
        assertFalse(editing());
    }

    @Test
    void aLineWithNoStockLeftIsAPopUpThatClosesTheEditorAndKeepsTheValue() throws SQLException {
        add(A, "3");
        TestDatabase.execute(fixture.database, "UPDATE book SET stock = 0 WHERE isbn = '" + A + "'");
        Swing.click(panel, "find");
        int before = prompts.problems.size();

        assertFalse(editQuantity(0, "1"));

        assertEquals(before + 1, prompts.problems.size());
        assertTrue(prompts.problems.get(before).contains("no stock left"), prompts.problems.get(before));
        assertTrue(page.log.isEmpty(), "not a typing mistake: nothing on the page");
        assertEquals(0, page.markedCount());
        assertEquals(3, Swing.cell(panel, "lines", 0, 2));
        assertFalse(editing());
    }

    @Test
    void savingWhileACellIsBeingEditedUsesTheTypedValueOrRefusesIt() throws Exception {
        chooseCustomer();
        add(A, "1");
        startEditing(0, "99");
        Swing.click(panel, "saveSale");

        assertEquals(1, page.log.size());
        assertTrue(page.marked("lines"));
        assertTrue(prompts.problems.isEmpty());
        assertEquals("0", fixture.query("SELECT count(*) FROM sale"));
        assertEquals(1, Swing.cell(panel, "lines", 0, 2));
        assertFalse(editing());

        startEditing(0, "4");
        Swing.click(panel, "saveSale");

        assertEquals("4", fixture.query("SELECT quantity FROM sale_item"));
        assertEquals("1", fixture.query("SELECT stock FROM book WHERE isbn = '" + A + "'"));
    }

    @Test
    void aRefreshWhileEditingKeepsTheEntryOnItsOwnLineOrRefusesIt() {
        add(A, "1");
        add(B, "1");
        startEditing(1, "3");
        Swing.click(panel, "find");

        assertEquals(1, Swing.cell(panel, "lines", 0, 2));
        assertEquals(3, Swing.cell(panel, "lines", 1, 2));
        assertFalse(editing());
        assertEquals(List.of(), prompts.problems);

        startEditing(0, "abc");
        Swing.click(panel, "find");

        assertEquals(1, Swing.cell(panel, "lines", 0, 2));
        assertEquals(3, Swing.cell(panel, "lines", 1, 2));
        assertFalse(editing());
        assertEquals(1, page.log.size());
        assertTrue(page.log.get(0).contains("Book A"), page.log.get(0));
        assertTrue(page.marked("lines"));
        assertTrue(prompts.problems.isEmpty());
    }
}
