package bookshop.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import bookshop.db.ReportStore;
import bookshop.model.BookInput;
import bookshop.model.CustomerInput;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Rectangle;
import java.math.BigDecimal;
import javax.swing.JComponent;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.table.TableCellRenderer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** The Books and Customers tables sit at the same place and have the same size, whatever the forms below them show. */
class MatchingTablesTest {

    private static final Dimension[] SIZES = {new Dimension(984, 560), new Dimension(1200, 800), new Dimension(900, 520)};

    private SalesFixture f;
    private MainTabs tabs;
    private CustomersPanel customers;
    private BooksPanel books;
    private JComponent[] everything;

    @BeforeEach
    void setUp() throws Exception {
        f = new SalesFixture();
        // A customer whose phone is free text from the old data: the red note appears under the phone box.
        bookshop.db.TestDatabase.insertCustomer(f.database, "Old Phone", "call after 5", "");
        f.customers.add(new CustomerInput("Zed Last", "+60 1234569", "Some notes"));
        f.books.add(new BookInput("9780000000099", "The Remarkably Long and Winding Title of a Very Thorough Book "
                + "About Everything", "Aiman Test", f.books.categories().get(0).id(), 2001,
                new BigDecimal("1234.50"), 12));
        SalesPanel sales = f.panel(new FakePrompts());
        Object[] made = Swing.onEdt(() -> new Object[] {
            new CustomersPanel(f.customers), new BooksPanel(f.books), sales,
            new ReportsPanel(new ReportStore(f.database), f.books, f.customers)});
        everything = new JComponent[] {(JComponent) made[0], (JComponent) made[1], sales, (JComponent) made[3]};
        customers = (CustomersPanel) made[0];
        books = (BooksPanel) made[1];
        tabs = Swing.onEdt(() -> new MainTabs((SalesPanel) made[2], customers, books, (ReportsPanel) made[3]));
        for (JComponent panel : new JComponent[] {customers, books}) {
            Swing.onEdt(((Reloadable) panel)::reload);
            Swing.settle(panel);
        }
    }

    /** Showing a tab reloads it; the next test must not drop the schema under those loads. */
    @AfterEach
    void quiet() {
        for (JComponent panel : everything) {
            Swing.settle(panel);
        }
    }

    private Rectangle scrollBounds(JComponent panel, Dimension size) {
        return Swing.onEdt(() -> {
            tabs.setSize(size);
            tabs.setSelectedComponent(panel);
            Swing.layoutAll(tabs);
            Swing.layoutAll(tabs);
            Component scroll = Swing.find(panel, "table", JTable.class).getParent().getParent();
            return SwingUtilities.convertRectangle(scroll.getParent(), scroll.getBounds(), tabs);
        });
    }

    private void assertMatch(String state) {
        for (Dimension size : SIZES) {
            Rectangle a = scrollBounds(customers, size);
            Rectangle b = scrollBounds(books, size);
            assertEquals(a, b, state + " at " + size.width + "x" + size.height);
        }
    }

    @Test
    void sameBoundsWhenAdding() {
        assertMatch("adding");
    }

    @Test
    void sameBoundsAndNoMovementWhileATypingMistakeShowsOnBothTabs() {
        Dimension size = SIZES[0];
        Rectangle booksBefore = scrollBounds(books, size);
        Rectangle customersBefore = scrollBounds(customers, size);
        Swing.settle(books);
        Swing.settle(customers);
        Swing.click(books, "save");
        Swing.click(customers, "save");
        assertTrue(Swing.onEdt(() -> Swing.find(books, "message", JTextArea.class).getText().length() > 0));
        assertTrue(Swing.onEdt(() -> Swing.find(customers, "message", JTextArea.class).getText().length() > 0));
        assertEquals(booksBefore, scrollBounds(books, size), "Books table moved");
        assertEquals(customersBefore, scrollBounds(customers, size), "Customers table moved");
        assertMatch("a message showing");
    }

    @Test
    void sameBoundsWhenEditing() {
        Swing.selectRow(books, 0);
        Swing.selectRow(customers, 0);
        assertMatch("editing");
    }

    @Test
    void sameBoundsWithOldPhoneValueAndNoMovementOnSelecting() {
        Dimension size = SIZES[0];
        Swing.selectRow(customers, 0);
        Rectangle before = scrollBounds(customers, size);
        int old = Swing.onEdt(() -> {
            JTable table = Swing.find(customers, "table", JTable.class);
            for (int i = 0; i < table.getRowCount(); i++) {
                if ("Old Phone".equals(table.getValueAt(i, 1))) {
                    return i;
                }
            }
            throw new IllegalStateException("no old phone customer");
        });
        Swing.selectRow(customers, old);
        assertTrue(Swing.onEdt(() -> Swing.find(customers, "oldPhone", javax.swing.JPanel.class).isVisible()));
        assertEquals(before, scrollBounds(customers, size), "selecting an old phone customer moved the table");
        assertMatch("old phone value");
    }

    @Test
    void sameBoundsAfterTheWindowMovesToAScaledScreen() {
        scrollBounds(customers, SIZES[0]);
        Swing.onEdt(() -> {
            ScreenChange.relayout(tabs);
            scale(tabs, 1.25f);
            for (var listener : tabs.getPropertyChangeListeners("graphicsConfiguration")) {
                listener.propertyChange(new java.beans.PropertyChangeEvent(tabs, "graphicsConfiguration", "a", "b"));
            }
        });
        Swing.onEdt(() -> { });
        for (JComponent panel : new JComponent[] {customers, books}) {
            Swing.selectRow(panel, 0);
        }
        assertMatch("125% scale");
        Rectangle a = scrollBounds(customers, SIZES[0]);
        assertTrue(a.height > 100, "the table has room");
    }

    private static void scale(Component component, float factor) {
        component.setFont(component.getFont().deriveFont(component.getFont().getSize2D() * factor));
        if (component instanceof Container container) {
            for (Component child : container.getComponents()) {
                scale(child, factor);
            }
        }
    }

    @Test
    void theFormsKeepTheirRowsTogetherAndNotesTakeTheSpare() {
        Dimension size = SIZES[1];
        scrollBounds(books, size);
        scrollBounds(customers, size);
        Swing.onEdt(() -> {
            tabs.setSelectedComponent(books);
            Swing.layoutAll(tabs);
            int isbn = Swing.find(books, "isbn", JComponent.class).getY();
            int year = Swing.find(books, "year", JComponent.class).getY();
            int title = Swing.find(books, "title", JComponent.class).getY();
            int author = Swing.find(books, "author", JComponent.class).getY();
            // Normal row spacing: each row is about one field high, not spread over the spare height.
            assertTrue(title - isbn < 40 && author - title < 40 && year - author < 40,
                    "Books rows were spread apart: " + isbn + "," + title + "," + author + "," + year);
            tabs.setSelectedComponent(customers);
            Swing.layoutAll(tabs);
            JTextArea notes = Swing.find(customers, "notes", JTextArea.class);
            Component box = notes.getParent().getParent();
            assertTrue(box.getHeight() >= box.getPreferredSize().height, "Notes shrank: " + box.getHeight());
        });
    }

    @Test
    void booksColumnsShowIsbnPriceAndStockInFullAndGiveTitleAndCategoryRoom() {
        scrollBounds(books, SIZES[0]);
        Swing.onEdt(() -> {
            JTable table = Swing.find(books, "table", JTable.class);
            for (int column : new int[] {0, 5, 6}) {
                int widest = widest(table, column);
                int width = table.getColumnModel().getColumn(column).getWidth();
                assertTrue(width >= widest, "column " + column + " is cut: " + width + " < " + widest);
            }
            assertTrue(table.getColumnModel().getColumn(1).getWidth() >= 330, "Title is narrow");
            assertTrue(table.getColumnModel().getColumn(3).getWidth() >= 170, "Category is narrow");
        });
    }

    private static int widest(JTable table, int column) {
        TableCellRenderer header = table.getTableHeader().getDefaultRenderer();
        int widest = header.getTableCellRendererComponent(table, table.getColumnName(column), false, false, -1, column)
                .getPreferredSize().width;
        for (int row = 0; row < table.getRowCount(); row++) {
            Component c = table.prepareRenderer(table.getCellRenderer(row, column), row, column);
            widest = Math.max(widest, c.getPreferredSize().width);
        }
        return widest;
    }
}
