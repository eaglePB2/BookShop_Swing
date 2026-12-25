package bookshop.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import bookshop.db.ReportStore;
import bookshop.model.BookInput;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Insets;
import java.awt.Rectangle;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import javax.swing.AbstractButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.border.Border;
import javax.swing.border.TitledBorder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Typing mistakes are shown on the page, the same way on all four tabs (P7). */
class PageMessageTest {

    private static final String A = "9780000000011";

    private SalesFixture f;
    private FakePrompts prompts;
    private BooksPanel books;
    private CustomersPanel customers;
    private SalesPanel sales;
    private ReportsPanel reports;
    private MainTabs tabs;
    private PageMessages bookPage;
    private PageMessages customerPage;
    private PageMessages salesPage;
    private PageMessages reportPage;

    @BeforeEach
    void setUp() throws Exception {
        f = new SalesFixture();
        prompts = new FakePrompts();
        sales = f.panel(prompts);
        Object[] made = Swing.onEdt(() -> new Object[] {new CustomersPanel(f.customers), new BooksPanel(f.books),
            new ReportsPanel(new ReportStore(f.database), f.books, f.customers)});
        customers = (CustomersPanel) made[0];
        books = (BooksPanel) made[1];
        reports = (ReportsPanel) made[2];
        for (WorkPanel p : List.of(customers, books, reports)) {
            p.prompts = prompts;
        }
        tabs = Swing.onEdt(() -> new MainTabs(sales, customers, books, reports));
        for (WorkPanel p : all()) {
            reload(p);
        }
        bookPage = PageMessages.watch(books);
        customerPage = PageMessages.watch(customers);
        salesPage = PageMessages.watch(sales);
        reportPage = PageMessages.watch(reports);
    }

    @AfterEach
    void quiet() {
        for (WorkPanel p : all()) {
            Swing.settle(p);
        }
    }

    private List<WorkPanel> all() {
        return List.of(sales, customers, books, reports);
    }

    private static void reload(WorkPanel p) {
        Swing.onEdt(p::reload);
        Swing.settle(p);
    }

    private PageMessages pageOf(WorkPanel p) {
        return p == books ? bookPage : p == customers ? customerPage : p == sales ? salesPage : reportPage;
    }

    /** The name of the box the typical mistake of this tab marks. */
    private String boxOf(WorkPanel p) {
        return p == books ? "isbn" : p == customers ? "name" : p == sales ? "quantity" : "limit";
    }

    /** Makes the typical mistake of the tab, as the user would. */
    private void mistake(WorkPanel p) {
        if (p == books || p == customers) {
            Swing.click(p, "save");
        } else if (p == sales) {
            addLine(A, "0");
        } else {
            Swing.type(p, "limit", "-1");
            Swing.click(p, "find");
        }
    }

    private void addLine(String isbn, String quantity) {
        Swing.type(sales, "bookFilter", isbn);
        Swing.type(sales, "quantity", quantity);
        Swing.click(sales, "addLine");
    }

    private void layout(WorkPanel p, int width) {
        Swing.onEdt(() -> tabs.setSize(width, 611));
        Swing.onEdt(() -> tabs.setSelectedComponent(p));
        Swing.settle(p);
        Swing.onEdt(() -> {
            Swing.layoutAll(tabs);
            Swing.layoutAll(tabs);
        });
    }

    private Rectangle boundsOf(Component c) {
        return Swing.onEdt(() -> {
            Swing.layoutAll(tabs);
            return SwingUtilities.convertRectangle(c.getParent(), c.getBounds(), tabs);
        });
    }

    private Rectangle tableBounds(WorkPanel p, String table) {
        return boundsOf(Swing.onEdt(() -> Swing.find(p, table, JTable.class).getParent().getParent()));
    }

    private JTextArea spot(WorkPanel p, String name) {
        return Swing.find(p, name, JTextArea.class);
    }

    /** Call on the event thread. */
    private List<JTextArea> spots(Container root) {
        List<JTextArea> found = new ArrayList<>();
        collect(root, found);
        return found;
    }

    private static void collect(Container root, List<JTextArea> found) {
        for (Component child : root.getComponents()) {
            if (child instanceof JTextArea area && PageMessages.isSpot(area)) {
                found.add(area);
            }
            if (child instanceof Container inner) {
                collect(inner, found);
            }
        }
    }

    private void enterPhone(String text) {
        Swing.onEdt(() -> Swing.find(customers, "phone", JTextField.class).replaceSelection(text));
        Swing.onEdt(() -> { });
    }

    // ---- 1 and 2: where the message sits, and nothing moves

    @Test
    void booksAndCustomersShowTheMessageOnTheHeadingLineToTheRightOfTheMode() {
        for (WorkPanel p : List.of(books, customers)) {
            layout(p, 984);
            mistake(p);
            Swing.onEdt(() -> {
                JLabel mode = Swing.find(p, "mode", JLabel.class);
                JTextArea message = spot(p, "message");
                assertSame(mode.getParent(), message.getParent());
                assertEquals(mode.getY(), message.getY());
                assertTrue(message.getX() >= mode.getX() + mode.getWidth());
                assertTrue(message.getWidth() > 300, "the message has room: " + message.getWidth());
                assertFalse(message.getText().isEmpty(), "the message is written in this spot");
            });
        }
    }

    @Test
    void aLongHeadingKeepsItsWholeWidthUntilAMessageShowsAndThenGivesWayWithATooltip() {
        String longText = "Editing book 9781111111111 - A very long title that goes on and on for quite a while";
        String longer = longText + ", and on, and on, and on, until it is nearly a row";
        for (WorkPanel p : List.of(books, customers)) {
            layout(p, 800);
            JLabel mode = Swing.onEdt(() -> Swing.find(p, "mode", JLabel.class));
            for (String heading : List.of(longText, longer)) {
                Swing.onEdt(() -> mode.setText(heading));
                layout(p, 800);
                int whole = Swing.onEdt(() -> mode.getFontMetrics(mode.getFont()).stringWidth(heading));
                assertTrue(Swing.onEdt(() -> mode.getWidth()) >= whole, "no message: the heading is not cut");
                assertEquals(heading, Swing.onEdt(() -> mode.getToolTipText()));
                mistake(p);
                layout(p, 800);
                int cut = Swing.onEdt(() -> mode.getWidth());
                int row = Swing.onEdt(() -> mode.getParent().getWidth());
                assertTrue(cut + spot(p, "message").getWidth() <= row, "the message keeps its room");
                assertTrue(cut >= row / 4, "the heading keeps a quarter of the row: " + cut);
                assertTrue(cut < whole || heading == longText, "the longer heading gives way: " + cut);
                assertEquals(heading, Swing.onEdt(() -> mode.getToolTipText()));
                assertShowsWhole(p, "message", "message beside a long heading");
                Swing.onEdt(p::clearMessage);
                layout(p, 800);
                assertTrue(Swing.onEdt(() -> mode.getWidth()) >= whole, "message gone: the whole width is back");
            }
        }
    }

    private int viewRowOf(WorkPanel p, int column, String text) {
        return Swing.onEdt(() -> {
            JTable table = Swing.find(p, "table", JTable.class);
            for (int i = 0; i < table.getRowCount(); i++) {
                if (text.equals(table.getValueAt(i, column))) {
                    return i;
                }
            }
            throw new IllegalStateException("no row " + text);
        });
    }

    private void assertBesideHeading(WorkPanel p, String what) {
        layout(p, 800);
        assertShowsWhole(p, "message", what);
        JLabel mode = Swing.find(p, "mode", JLabel.class);
        assertTrue(Swing.onEdt(() -> mode.getWidth() + spot(p, "message").getWidth() <= mode.getParent().getWidth()), what);
    }

    @Test
    void theLongestBooksMessagesShowWholeBesideALongHeadingAt800() throws Exception {
        int category = f.books.categories().get(0).id();
        String title = "The Remarkably Long and Winding Title of a Very Thorough Book About Everything and More";
        f.books.add(new BookInput("9781111", title + " (the removed one, with an even longer title than that)",
                "Siti Example", category, 2001, new BigDecimal("5.00"), 3));
        f.books.deactivate(Integer.parseInt(f.query("SELECT id FROM book WHERE isbn = '9781111'")));
        f.books.add(new BookInput("9782222", title, "Siti Example", category, 2001, new BigDecimal("5.00"), 3));
        reload(books);
        layout(books, 800);
        String[][] cases = {{"isbn", "9781111"}, {"isbn", A}, {"isbn", "abc"}, {"title", ""}, {"year", "abc"},
            {"price", "x"}, {"price", "1e1"}, {"price", "123456789"}, {"price", "1.234"}, {"stock", "abc"},
            {"stock", "-3"}};
        for (String[] c : cases) {
            Swing.click(books, "new");
            Swing.selectRow(books, viewRowOf(books, 1, title));
            Swing.type(books, c[0], c[1]);
            Swing.click(books, "save");
            assertBesideHeading(books, c[0] + "=" + c[1] + ": " + bookPage.current());
        }
    }

    @Test
    void theLongestCustomersMessagesShowWholeBesideALongHeadingAt800() throws Exception {
        String name = "Aiman bin Abdullah al-Rashid Test-Customer with a Very Long Family Name Indeed";
        f.customers.add(new bookshop.model.CustomerInput(name, "+60 1234569", ""));
        reload(customers);
        layout(customers, 800);
        String longPaste = "01a2 call me after five, ask for the manager, ".repeat(8);
        String longCode = "+99 " + "123456789".repeat(30);
        Runnable[] makes = {
            () -> Swing.type(customers, "name", ""),
            () -> Swing.type(customers, "phone", "12"),
            () -> enterPhone(longPaste),
            () -> enterPhone(longCode),
            () -> enterPhone("+99 123456789")};
        for (Runnable make : makes) {
            Swing.click(customers, "new");
            Swing.selectRow(customers, viewRowOf(customers, 1, name));
            make.run();
            if (customerPage.current().isEmpty()) {
                Swing.click(customers, "save");
            }
            assertBesideHeading(customers, customerPage.current());
        }
    }

    @Test
    void tablesDoNotMoveOrChangeHeightWhenAMessageShowsAndGoes() {
        for (WorkPanel p : all()) {
            layout(p, 984);
            Rectangle before = tableBounds(p, "table");
            Rectangle lines = p == sales ? tableBounds(p, "lines") : null;
            mistake(p);
            assertFalse(pageOf(p).current().isEmpty(), p.getClass().getSimpleName());
            assertEquals(before, tableBounds(p, "table"), p.getClass().getSimpleName());
            if (lines != null) {
                assertEquals(lines, tableBounds(p, "lines"));
            }
            Swing.onEdt(p::clearMessage);
            assertEquals(before, tableBounds(p, "table"), p.getClass().getSimpleName());
        }
    }

    @Test
    void theRoomForOneOrTwoLinesIsAlwaysThereAndTheSpotsSitNearTheirBoxes() {
        for (WorkPanel p : all()) {
            layout(p, 984);
            for (JTextArea area : Swing.onEdt(() -> spots(p))) {
                int line = Swing.onEdt(() -> area.getFontMetrics(area.getFont()).getHeight());
                assertEquals(budget(area) * line, area.getHeight(), area.getName());
            }
        }
        for (WorkPanel p : all()) {
            layout(p, 984);
            JTextArea area = Swing.onEdt(() -> spots(p).get(0));
            int empty = Swing.onEdt(() -> area.getHeight());
            mistake(p);
            assertFalse(pageOf(p).current().isEmpty(), p.getClass().getSimpleName());
            assertEquals(empty, (int) Swing.onEdt(() -> area.getHeight()), "no room was taken when text appeared");
        }
        layout(sales, 984);
        Swing.onEdt(() -> {
            Rectangle search = rel(sales, Swing.find(sales, "search", Component.class));
            Rectangle searchMessage = rel(sales, spot(sales, "searchMessage"));
            assertTrue(searchMessage.y >= search.y + search.height && searchMessage.y < search.y + 3 * search.height);
            Container box = spot(sales, "saleMessage").getParent();
            while (box != null && !(box instanceof JPanel panel && panel.getBorder() instanceof TitledBorder)) {
                box = box.getParent();
            }
            assertNotNull(box, "the sale message sits inside the New sale box");
            assertTrue(SwingUtilities.isDescendingFrom(Swing.find(sales, "lines", JTable.class), box));
        });
        layout(reports, 984);
        Swing.onEdt(() -> {
            Rectangle from = rel(reports, Swing.find(reports, "from", Component.class));
            Rectangle dates = rel(reports, spot(reports, "dateMessage"));
            Rectangle limit = rel(reports, Swing.find(reports, "limit", Component.class));
            Rectangle limitMessage = rel(reports, spot(reports, "limitMessage"));
            assertTrue(dates.y >= from.y + from.height && dates.y < from.y + 3 * from.height);
            assertTrue(limitMessage.y >= limit.y + limit.height && limitMessage.y < limit.y + 3 * limit.height);
        });
    }

    private static Rectangle rel(Container root, Component c) {
        return SwingUtilities.convertRectangle(c.getParent(), c.getBounds(), root);
    }

    // ---- 3: one at a time

    @Test
    void aNewMistakeReplacesTheOldOneAndUnmarksItsBox() {
        Swing.click(sales, "saveSale");
        assertTrue(salesPage.marked("customerFilter"));
        String first = salesPage.current();

        addLine(A, "0");

        assertTrue(salesPage.marked("quantity"));
        assertFalse(salesPage.marked("customerFilter"));
        assertEquals(1, salesPage.markedCount());
        assertEquals(salesPage.log.get(1), salesPage.current());
        assertFalse(salesPage.current().contains(first));
        assertEquals(2, salesPage.log.size());
        assertTrue(prompts.problems.isEmpty());

        Swing.type(reports, "from", "x");
        Swing.click(reports, "find");
        Swing.type(reports, "to", "y");
        Swing.click(reports, "find");
        assertEquals(1, reportPage.markedCount());
        assertTrue(reportPage.marked("from"));
    }

    // ---- 4: when it goes

    @Test
    void changingTheMarkedBoxRemovesMessageBorderAndDescription() {
        for (WorkPanel p : List.of(books, customers, sales, reports)) {
            Border original = Swing.onEdt(() -> PageMessages.frame(Swing.find(p, boxOf(p), JComponent.class)).getBorder());
            mistake(p);
            assertEquals(1, pageOf(p).markedCount());
            assertEquals(pageOf(p).current(), pageOf(p).description(boxOf(p)));
            Swing.type(p, boxOf(p), "7");
            assertEquals("", pageOf(p).current());
            assertEquals(0, pageOf(p).markedCount());
            assertNull(pageOf(p).description(boxOf(p)));
            assertSame(original, Swing.onEdt(() -> PageMessages.frame(Swing.find(p, boxOf(p), JComponent.class)).getBorder()));
        }
    }

    @Test
    void aTryThatGetsPastTheCheckRemovesTheMessageWithoutTouchingTheBox() {
        Swing.click(sales, "saveSale");
        assertTrue(salesPage.marked("customerFilter"));
        Swing.type(sales, "bookFilter", A);
        assertEquals(1, salesPage.markedCount(), "typing elsewhere does not remove it");
        Swing.click(sales, "addLine");
        assertEquals("", salesPage.current());
        assertEquals(0, salesPage.markedCount());

        enterPhone("0123456789");
        enterPhone("01a2 call me");
        assertTrue(customerPage.marked("phone"));
        Swing.type(customers, "name", "Aiman Test");
        assertEquals(1, customerPage.markedCount(), "typing elsewhere does not remove it");
        Swing.click(customers, "save");
        assertEquals("", customerPage.current());
        assertEquals(0, customerPage.markedCount());
    }

    @Test
    void leavingTheFormRemovesTheMessage() throws Exception {
        f.books.add(new BookInput("9781111", "Moon Tales", "Siti Example", f.books.categories().get(0).id(), 2001,
                new BigDecimal("5.00"), 3));
        reload(books);
        Swing.click(books, "save");
        assertEquals(1, bookPage.markedCount());
        Swing.click(books, "new");
        assertEquals("", bookPage.current());
        assertEquals(0, bookPage.markedCount());

        Swing.click(books, "save");
        Swing.selectRow(books, 0);
        assertEquals("", bookPage.current());
        assertEquals(0, bookPage.markedCount());

        Swing.click(books, "new");
        Swing.click(books, "save");

        Swing.click(customers, "save");
        Swing.click(customers, "new");
        assertEquals("", customerPage.current());
        assertEquals(0, customerPage.markedCount());

        addLine(A, "0");
        Swing.click(sales, "reset");
        assertEquals("", salesPage.current());
        assertEquals(0, salesPage.markedCount());
    }

    @Test
    void aSearchActionNeverClearsAMessageAboutABooksOrCustomersForm() {
        // Find, Enter in the search box and Clear only touch the search, not the form.
        for (WorkPanel p : List.of(books, customers)) {
            Swing.click(p, "save");
            String message = pageOf(p).current();
            assertFalse(message.isEmpty());
            Swing.click(p, "find");
            Swing.search(p, "x");
            Swing.click(p, "clear");
            assertEquals(message, pageOf(p).current(), p.getClass().getSimpleName());
            assertTrue(pageOf(p).marked(boxOf(p)), p.getClass().getSimpleName());
        }
    }

    @Test
    void aSearchActionNeverClearsAMessageAboutTheNewSaleBox() {
        Swing.click(sales, "saveSale");
        String sale = salesPage.current();
        assertTrue(salesPage.marked("customerFilter"));
        Swing.click(sales, "find");
        Swing.search(sales, "x");
        Swing.click(sales, "clear");
        assertEquals(sale, salesPage.current());
        assertTrue(salesPage.marked("customerFilter"));
    }

    @Test
    void aSearchActionClearsAMessageAboutTheSearchWhenItGetsPastTheCheck() {
        Swing.onEdt(() -> Swing.find(sales, "byDate", AbstractButton.class).setSelected(true));
        Swing.search(sales, "yesterday");
        assertTrue(salesPage.marked("search"));
        Swing.search(sales, "yesterday");
        assertEquals(2, salesPage.log.size(), "the same mistake again replaces the message");
        assertTrue(salesPage.marked("search"));
        // the same text is a good name search: the box is not touched, but the try gets past the check
        Swing.onEdt(() -> Swing.find(sales, "byName", AbstractButton.class).setSelected(true));
        Swing.click(sales, "find");
        assertEquals("", salesPage.current());
        assertEquals(0, salesPage.markedCount());
    }

    @Test
    void reportsRecheckBothDatesAndLimitOnEveryShowAndQuickButton() {
        Swing.type(reports, "from", "x");
        Swing.click(reports, "find");
        Swing.click(reports, "find");
        assertEquals(2, reportPage.log.size(), "Show again without changes: replaced, not removed");
        assertTrue(reportPage.marked("from"));

        Swing.type(reports, "limit", "-1");
        Swing.onEdt(() -> reports.today = () -> java.time.LocalDate.of(2026, 5, 17));
        Swing.click(reports, "today");
        assertTrue(reportPage.marked("limit"), "the limit is still wrong");
        assertEquals(1, reportPage.markedCount());
        assertTrue(reportPage.current().contains("limit"), reportPage.current());
        assertEquals("17/05/2026", Swing.text(reports, "from"));

        // Export sales checks the dates only: it must not remove a message about the limit.
        reports.files = (parent, name) -> java.util.Optional.empty();
        Swing.click(reports, "exportSales");
        assertTrue(reportPage.marked("limit"));
        Swing.type(reports, "to", "tomorrow");
        Swing.click(reports, "exportSales");
        assertTrue(reportPage.marked("to"));
        assertEquals(1, reportPage.markedCount());
    }

    @Test
    void aLimitMistakeTakesTheLineOfTheNoBooksNoteAndTheNoteComesBack() {
        Swing.type(reports, "limit", "2");
        Swing.click(reports, "find");
        JLabel note = Swing.find(reports, "empty", JLabel.class);
        assertEquals("No books at or below 2.", Swing.onEdt(note::getText));
        assertTrue(Swing.onEdt(note::isShowing) || Swing.onEdt(note::isVisible));
        layout(reports, 984);
        Rectangle table = tableBounds(reports, "table");
        int noteY = boundsOf(note).y;

        Swing.type(reports, "limit", "-1");
        Swing.click(reports, "find");
        assertFalse(Swing.onEdt(note::isVisible), "the note gives way to the mistake");
        assertEquals("No books at or below 2.", Swing.onEdt(note::getText), "its text is kept");
        assertEquals(noteY, boundsOf(spot(reports, "limitMessage")).y, "same line");
        assertEquals(table, tableBounds(reports, "table"));

        Swing.type(reports, "limit", "2");
        assertTrue(Swing.onEdt(note::isVisible), "the note is back");
        assertEquals(noteY, boundsOf(note).y);
        assertEquals(table, tableBounds(reports, "table"));
    }

    @Test
    void everyMessageOfAOneLineSpotFitsOnOneLineAt800() {
        layout(sales, 800);
        String[][] searches = {{"byDate", "yesterday"}, {"byDate", "1/12/26"}, {"byDate", "001/12/2026"},
            {"byDate", "31/2/2026"}, {"byCustomer", "abc"}, {"byCustomer", "1.5"}, {"byCustomer", "-1"},
            {"byCustomer", "99999999999999999999"}};
        for (String[] s : searches) {
            Swing.onEdt(() -> Swing.find(sales, s[0], AbstractButton.class).setSelected(true));
            Swing.search(sales, s[1]);
            assertShowsWhole(sales, "searchMessage", s[0] + " " + s[1]);
        }
        layout(reports, 800);
        String today = "25/12/2026";
        String[][] bad = {{"from", "x", "dateMessage"}, {"from", "31/02/2026", "dateMessage"},
            {"from", "1/12/26", "dateMessage"}, {"to", "tomorrow", "dateMessage"}, {"to", "001/12/2026", "dateMessage"},
            {"from", "02/01/2099", "dateMessage"}, {"limit", "-1", "limitMessage"}, {"limit", "abc", "limitMessage"},
            {"limit", "1.5", "limitMessage"}, {"limit", "", "limitMessage"}, {"limit", "99999999999", "limitMessage"}};
        for (String[] b : bad) {
            Swing.type(reports, "from", "01/12/2026");
            Swing.type(reports, "to", today);
            Swing.type(reports, "limit", "5");
            Swing.type(reports, b[0], b[1]);
            Swing.click(reports, "find");
            assertShowsWhole(reports, b[2], b[0] + " " + b[1]);
        }
    }

    @Test
    void aLoadTheUserDidNotAskForKeepsTheMessageAndTheBorder() throws Exception {
        // Books: a price mistake, then the category box is marked; both survive a reload (it resets the category model).
        Swing.type(books, "isbn", "9783333");
        Swing.type(books, "title", "New Book");
        Swing.type(books, "author", "Aiman Test");
        Swing.type(books, "year", "2010");
        Swing.type(books, "price", "x");
        Swing.click(books, "save");
        reload(books);
        assertTrue(bookPage.marked("price"));
        Swing.type(books, "price", "10");
        Swing.onEdt(() -> Swing.find(books, "category", JComboBox.class).setSelectedIndex(-1));
        Swing.click(books, "save");
        assertTrue(bookPage.marked("category"), bookPage.current());
        String message = bookPage.current();
        reload(books);
        assertTrue(bookPage.marked("category"));
        assertEquals(message, bookPage.current());
        // A tab switch away and back reloads too.
        Swing.onEdt(() -> tabs.setSelectedComponent(customers));
        Swing.settle(customers);
        Swing.onEdt(() -> tabs.setSelectedComponent(books));
        Swing.settle(books);
        assertTrue(bookPage.marked("category"));

        // Customers: a refused paste.
        enterPhone("01a2 call me");
        reload(customers);
        assertTrue(customerPage.marked("phone"));

        // Sales: a picker box (its list is rebuilt by the load) and the search text.
        Swing.click(sales, "saveSale");
        reload(sales);
        assertTrue(salesPage.marked("customerFilter"));
        Swing.onEdt(() -> Swing.find(sales, "byDate", AbstractButton.class).setSelected(true));
        Swing.search(sales, "yesterday");
        assertTrue(salesPage.marked("search"));
        reload(sales);
        assertTrue(salesPage.marked("search"));
        assertEquals(1, salesPage.markedCount());

        // Reports: the limit.
        Swing.type(reports, "limit", "-1");
        Swing.click(reports, "find");
        reload(reports);
        assertTrue(reportPage.marked("limit"));
        assertTrue(prompts.problems.isEmpty());
    }

    // ---- 5: messages from the database

    @Test
    void aDuplicateIsbnFromTheDatabaseSurvivesALoadThatEndsAtTheSameTime() throws Exception {
        f.books.add(new BookInput("9781111", "Moon Tales", "Siti Example", f.books.categories().get(0).id(), 2001,
                new BigDecimal("5.00"), 3));
        reload(books);
        Swing.type(books, "isbn", "978-1-111");
        Swing.type(books, "title", "Other");
        Swing.type(books, "author", "Aiman Test");
        Swing.type(books, "year", "2010");
        Swing.type(books, "price", "10");
        for (int i = 0; i < 5; i++) {
            Swing.onEdt(() -> {
                Swing.find(books, "save", AbstractButton.class).doClick();
                books.reload();
            });
            Swing.settle(books);
            assertTrue(bookPage.marked("isbn"), "round " + i);
            assertTrue(bookPage.current().contains("9781111"), "round " + i);
        }
        assertEquals(1, bookPage.markedCount());
        assertTrue(prompts.problems.isEmpty());
    }

    @Test
    void aMessageSurvivesALoadThatIsStillRunningWhenItAppearsAndThenEnds() throws Exception {
        GatedPanel gated = Swing.onEdt(GatedPanel::new);
        PageMessages page = PageMessages.watch(gated);
        Swing.onEdt(() -> Swing.find(gated, "search", JTextField.class).setText("x"));
        gated.hold("x");
        Swing.onEdt(gated::reload);
        gated.awaitStarted("x");

        Swing.onEdt(() -> gated.reject("search", "That ISBN is taken."));
        gated.release("x");
        gated.awaitFinished();

        assertEquals("That ISBN is taken.", page.current());
        assertTrue(page.marked("search"));
        assertEquals(1, Swing.rows(gated));
    }

    // ---- 6: readable at 800 px, and the border does not change anything

    /** The lines a spot reserves: one under the Sales search and the Reports dates and limit, else two. */
    private static int budget(JTextArea area) {
        return List.of("searchMessage", "dateMessage", "limitMessage").contains(area.getName()) ? 1 : 2;
    }

    private static boolean wholeTextShows(JTextArea area) {
        return Swing.onEdt(() -> {
            try {
                java.awt.geom.Rectangle2D end = area.modelToView2D(area.getText().length());
                int line = area.getFontMetrics(area.getFont()).getHeight();
                return end.getMaxY() <= area.getHeight() - area.getInsets().bottom + 1
                        && end.getY() < budget(area) * line && area.getX() + area.getWidth() <= 800;
            } catch (javax.swing.text.BadLocationException e) {
                throw new IllegalStateException(e);
            }
        });
    }

    private void assertShowsWhole(WorkPanel p, String spotName, String what) {
        JTextArea area = spot(p, spotName);
        assertFalse(area.getText().isEmpty(), what);
        assertTrue(wholeTextShows(area), what + ": " + area.getText());
    }

    @Test
    void theLongestMessagesShowWholeAt800Pixels() throws Exception {
        int category = f.books.categories().get(0).id();
        f.books.add(new BookInput("9781111", "The Remarkably Long and Winding Title of a Very Thorough Book About "
                + "Everything", "Siti Example", category, 2001, new BigDecimal("5.00"), 3));
        f.books.deactivate(Integer.parseInt(f.query("SELECT id FROM book WHERE isbn = '9781111'")));
        f.books.add(new BookInput("9782222", "Sun Stories", "Siti Example", category, 2001, new BigDecimal("5.00"), 3));
        reload(books);
        layout(books, 800);
        Swing.selectRow(books, 2);
        Swing.type(books, "isbn", "9781111");
        Swing.click(books, "save");
        assertShowsWhole(books, "message", "removed ISBN");
        Swing.type(books, "isbn", A);
        Swing.click(books, "save");
        assertShowsWhole(books, "message", "duplicate ISBN");

        layout(customers, 800);
        enterPhone("01a2 call me, a very long text with letters in it");
        assertShowsWhole(customers, "message", "phone letters");
        enterPhone("+99 123456789");
        assertShowsWhole(customers, "message", "phone code");
        Swing.type(customers, "name", "Aiman Test");
        Swing.type(customers, "phone", "012");
        Swing.click(customers, "save");
        assertShowsWhole(customers, "message", "phone length");

        layout(sales, 800);
        addLine(A, "3");
        addLine(A, "3");
        assertShowsWhole(sales, "saleMessage", "quantity");
        Swing.click(sales, "saveSale");
        assertShowsWhole(sales, "saleMessage", "customer");
        Swing.onEdt(() -> Swing.find(sales, "byDate", AbstractButton.class).setSelected(true));
        Swing.search(sales, "yesterday");
        assertShowsWhole(sales, "searchMessage", "search");

        layout(reports, 800);
        Swing.type(reports, "limit", "-1");
        Swing.click(reports, "find");
        assertShowsWhole(reports, "limitMessage", "limit");
        Swing.type(reports, "from", "31/02/2026");
        Swing.click(reports, "find");
        assertShowsWhole(reports, "dateMessage", "date");
        Swing.type(reports, "from", "02/01/2099");
        Swing.click(reports, "find");
        assertShowsWhole(reports, "dateMessage", "from after to");
    }

    @Test
    void theRedBorderKeepsTheSizeAndTheOriginalBorderComesBackSame() {
        String[][] boxes = {
            {"books", "isbn"}, {"books", "title"}, {"books", "category"}, {"books", "price"},
            {"customers", "name"}, {"customers", "phone"}, {"customers", "notes"},
            {"sales", "search"}, {"sales", "bookFilter"}, {"sales", "customerFilter"}, {"sales", "bookPicker"},
            {"sales", "customerPicker"}, {"sales", "quantity"}, {"sales", "lines"},
            {"reports", "from"}, {"reports", "to"}, {"reports", "limit"}};
        for (String[] box : boxes) {
            WorkPanel p = box[0].equals("books") ? books : box[0].equals("customers") ? customers
                    : box[0].equals("sales") ? sales : reports;
            layout(p, 984);
            JComponent field = Swing.find(p, box[1], JComponent.class);
            JComponent frame = Swing.onEdt(() -> PageMessages.frame(field));
            Border original = Swing.onEdt(() -> frame.getBorder());
            Insets insets = Swing.onEdt(() -> frame.getInsets());
            Dimension preferred = Swing.onEdt(() -> frame.getPreferredSize());
            Dimension size = Swing.onEdt(() -> frame.getSize());

            Swing.onEdt(() -> p.reject(box[1], "A mistake in " + box[1]));
            Swing.onEdt(() -> Swing.layoutAll(tabs));

            String what = box[0] + "/" + box[1];
            assertTrue(Swing.onEdt(() -> frame.getBorder()) instanceof FieldMessage.RedBorder, what);
            assertEquals(insets, Swing.onEdt(() -> frame.getInsets()), what);
            assertEquals(preferred, Swing.onEdt(() -> frame.getPreferredSize()), what);
            assertEquals(size, Swing.onEdt(() -> frame.getSize()), what);
            assertEquals("A mistake in " + box[1], Swing.onEdt(() -> field.getAccessibleContext().getAccessibleDescription()), what);

            Swing.onEdt(p::clearMessage);
            assertSame(original, Swing.onEdt(() -> frame.getBorder()), what);
            assertNull(Swing.onEdt(() -> field.getAccessibleContext().getAccessibleDescription()), what);
        }
    }

    @Test
    void aMistakeInThePickerListIsMarkedWhicheverOfItsTwoBoxesIsChanged() {
        Swing.click(sales, "saveSale");
        assertTrue(salesPage.marked("customerFilter"));
        Swing.onEdt(() -> Swing.find(sales, "customerPicker", JComboBox.class).setSelectedIndex(1));
        assertEquals("", salesPage.current());
        assertEquals(0, salesPage.markedCount());
    }

    @Test
    void aWrongQuantityInTheLinesTableIsMarkedOnTheTableAndGoesWhenFixed() {
        addLine(A, "3");
        assertFalse(editQuantity("0"));
        assertTrue(salesPage.marked("lines"));
        assertTrue(salesPage.current().contains("Book A"), salesPage.current());
        assertEquals(1, salesPage.log.size());
        assertTrue(prompts.problems.isEmpty());
        assertTrue(editQuantity("2"));
        assertEquals("", salesPage.current());
        assertEquals(0, salesPage.markedCount());
    }

    private boolean editQuantity(String typed) {
        return Swing.onEdt(() -> {
            JTable table = Swing.find(sales, "lines", JTable.class);
            assertTrue(table.editCellAt(0, 2));
            ((JTextField) table.getEditorComponent()).setText(typed);
            boolean ok = table.getCellEditor().stopCellEditing();
            if (!ok) {
                table.getCellEditor().cancelCellEditing();
            }
            return ok;
        });
    }

    // ---- 7: relayout

    @Test
    void messageBorderAndRoomSurviveTheRelayoutOfAScreenChange() {
        for (WorkPanel p : List.of(books, sales)) {
            layout(p, 984);
            mistake(p);
            String message = pageOf(p).current();
            Rectangle table = tableBounds(p, "table");
            int height = Swing.onEdt(() -> spots(p).get(0).getHeight());
            Swing.onEdt(() -> {
                ScreenChange.relayout(tabs);
                for (var listener : tabs.getPropertyChangeListeners("graphicsConfiguration")) {
                    listener.propertyChange(new java.beans.PropertyChangeEvent(tabs, "graphicsConfiguration", "a", "b"));
                }
            });
            Swing.onEdt(() -> { });
            Swing.onEdt(() -> Swing.layoutAll(tabs));
            assertEquals(message, pageOf(p).current());
            assertTrue(pageOf(p).marked(boxOf(p)));
            assertEquals(table, tableBounds(p, "table"));
            assertEquals(height, (int) Swing.onEdt(() -> spots(p).get(0).getHeight()));
        }
    }

    // ---- 8: one mechanism

    @Test
    void thePhoneFieldStillReportsARefusalToItsOwner() {
        List<String> told = new ArrayList<>();
        PhoneField field = Swing.onEdt(() -> new PhoneField(told::add));
        Swing.onEdt(() -> field.number.replaceSelection("01a2 call me"));
        Swing.onEdt(() -> { });
        assertEquals(1, told.size());
        assertTrue(told.get(0).contains("only digits"), told.get(0));
    }

    @Test
    void thingsChangedElsewhereStayPopUpsAndLeaveThePageAlone() throws Exception {
        f.books.add(new BookInput("9781111", "Moon Tales", "Siti Example", f.books.categories().get(0).id(), 2001,
                new BigDecimal("5.00"), 3));
        reload(books);
        Swing.selectRow(books, 0);
        bookshop.db.TestDatabase.execute(f.database, "UPDATE book SET stock = 7");
        Swing.type(books, "stock", "9");
        Swing.click(books, "save");
        assertEquals(1, prompts.problems.size());
        assertTrue(bookPage.log.isEmpty());
        assertEquals(0, bookPage.markedCount());
    }
}
