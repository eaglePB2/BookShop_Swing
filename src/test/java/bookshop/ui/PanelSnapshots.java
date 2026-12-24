package bookshop.ui;

import bookshop.db.BookStore;
import bookshop.db.CustomerStore;
import bookshop.db.Database;
import bookshop.db.ReportStore;
import bookshop.db.TestDatabase;
import bookshop.model.BookInput;
import bookshop.model.CustomerInput;
import bookshop.model.SaleLineInput;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.UIManager;
import org.junit.jupiter.api.Test;

/** Paints each panel to docs/qa/*.png (git-ignored) so the layout can be looked at without a screen. */
class PanelSnapshots {

    private static final Path OUT = Path.of("docs", "qa");

    private static void paint(JPanel panel, String file) throws IOException {
        paint(panel, file, 1000, 600);
    }

    private static void paint(JPanel panel, String file, int width, int height) throws IOException {
        Files.createDirectories(OUT);
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Swing.onEdt(() -> {
            // A window does this when it shows the table; without one the header would be missing.
            JTable table = Swing.find(panel, "table", JTable.class);
            ((JScrollPane) table.getParent().getParent()).setColumnHeaderView(table.getTableHeader());
            panel.setSize(width, height);
            Swing.layoutAll(panel);
            Graphics2D g = image.createGraphics();
            panel.paint(g);
            g.dispose();
        });
        ImageIO.write(image, "png", OUT.resolve(file).toFile());
    }

    @Test
    void books() throws Exception {
        Database database = TestDatabase.fresh();
        TestDatabase.execute(database, "INSERT INTO category (name) VALUES ('Fiction'), ('Science'), "
                + "('Children''s Picture Books and Illustrated Stories')");
        BookStore store = new BookStore(database);
        BooksPanel panel = Swing.onEdt(() -> new BooksPanel(store));
        paint(panel, "p2-books-empty.png");
        for (int i = 1; i <= 15; i++) {
            store.add(book(i, store));
        }
        Swing.onEdt(panel::reload);
        Swing.settle(panel);
        paint(panel, "p2-books.png");
        Swing.selectRow(panel, 2);
        paint(panel, "p2-books-editing.png");
    }

    private static BookInput book(int i, BookStore store) throws SQLException {
        String title = i == 3 ? "The Remarkably Long and Winding Title of a Very Thorough Book About Everything"
                : "Sample Book " + i;
        String author = i == 4 ? "Siti Example, Aiman Test, and the Whole Example Editorial Team" : "Aiman Test";
        BigDecimal price = i == 5 ? new BigDecimal("1234.50") : new BigDecimal(i * 7 + ".90");
        int category = store.categories().get(i % 3).id();
        return new BookInput("97800000000" + (10 + i), title, author, category, 1990 + i, price, i * 13 % 60);
    }

    @Test
    void customers() throws Exception {
        String previous = UIManager.getLookAndFeel().getClass().getName();
        UIManager.setLookAndFeel("com.sun.java.swing.plaf.windows.WindowsLookAndFeel");
        try {
            paintCustomers();
        } finally {
            UIManager.setLookAndFeel(previous);
        }
    }

    private void paintCustomers() throws Exception {
        Database database = TestDatabase.fresh();
        CustomerStore store = new CustomerStore(database);
        CustomersPanel panel = Swing.onEdt(() -> new CustomersPanel(store));
        paint(panel, "p3b-customers-new.png");
        String[] numbers = {"+60 123456789", "+65 91234567", "+673 2345678", "+44 7911123456", "+1 2025550123"};
        for (int i = 1; i <= 15; i++) {
            String notes = i == 2 ? "Prefers email.\nOrders science titles every month and asks for the "
                    + "newest editions before they reach the shelf; please call when they arrive." : "";
            String phone = i == 3 ? "call after 5, ask for Aiman" : numbers[i % numbers.length];
            String who = i % 2 == 0 ? "Siti Example " + i : "Aiman Test " + i;
            if (i == 3) {
                TestDatabase.insertCustomer(database, who, phone, notes);
            } else {
                store.add(new CustomerInput(who, phone, notes));
            }
        }
        Swing.onEdt(panel::reload);
        Swing.settle(panel);
        Swing.onEdt(() -> {
            Swing.find(panel, "name", javax.swing.JTextField.class).setText("Fresh Customer");
            Swing.find(panel, "phoneCountry", javax.swing.JComboBox.class).setSelectedIndex(1);
        });
        Swing.type(panel, "phone", "012-345 6789");
        paint(panel, "p3b-customers-typing.png");
        Swing.selectRow(panel, 1);
        paint(panel, "p3b-customers-saved-number.png");
        Swing.selectRow(panel, 2);
        paint(panel, "p3b-customers-old-value.png");
    }

    @Test
    void reports() throws Exception {
        String previous = UIManager.getLookAndFeel().getClass().getName();
        UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        try {
            paintReports();
        } finally {
            UIManager.setLookAndFeel(previous);
        }
    }

    private void paintReports() throws Exception {
        SalesFixture f = new SalesFixture();
        TestDatabase.execute(f.database, "UPDATE book SET stock = 50");
        ReportsPanel panel = Swing.onEdt(() -> new ReportsPanel(new ReportStore(f.database), f.books, f.customers));
        Swing.onEdt(panel::reload);
        Swing.settle(panel);
        paint(panel, "p4-reports-empty.png");
        f.books.add(new BookInput("9780000000035", "The Remarkably Long and Winding Title of a Very Thorough Book "
                + "About Everything", "Siti Example, Aiman Test, and the Whole Example Editorial Team",
                f.books.categories().get(0).id(), 2001, new BigDecimal("1234.50"), 0));
        f.books.add(new BookInput("9780000000042", "\u4e2d\u6587\u4e66\u540d\u7684\u4f8b\u5b50", "\u738b\u5c0f\u660e",
                f.books.categories().get(0).id(), 2005, new BigDecimal("25.00"), 2));
        TestDatabase.execute(f.database, "UPDATE book SET stock = 4 WHERE isbn = '9780000000011'");
        int sale = f.sales.save(1, f.staff.id(), List.of(new SaleLineInput(f.bookA, 3, new BigDecimal("10.50")),
                new SaleLineInput(f.bookB, 2, new BigDecimal("3.00"))));
        f.sales.voidSale(f.sales.save(2, f.staff.id(), List.of(new SaleLineInput(f.bookB, 1, new BigDecimal("3.00")))));
        Swing.onEdt(panel::reload);
        Swing.settle(panel);
        paint(panel, "p4-reports.png");
        paint(panel, "p4-reports-narrow.png", 800, 500);
    }

    @Test
    void sales() throws Exception {
        SalesFixture f = new SalesFixture();
        SalesPanel panel = f.panel(new FakePrompts());
        paintSales(panel, "p3-sales-empty.png");
        seedSales(f);
        Swing.onEdt(panel::reload);
        Swing.settle(panel);
        paintSales(panel, "p3-sales.png");
        Swing.type(panel, "customerFilter", "Aiman");
        for (String isbn : List.of("9780000000011", "9780000000028", "9780000000035")) {
            Swing.type(panel, "bookFilter", isbn);
            Swing.type(panel, "quantity", "2");
            Swing.click(panel, "addLine");
        }
        // The third book is both short of stock and at a new price: the Note column shows both.
        TestDatabase.execute(f.database, "UPDATE book SET stock = 1, price = 1300.00 WHERE isbn = '9780000000035'");
        Swing.click(panel, "find");
        paintSales(panel, "p3-sales-new-sale.png");
        Swing.onEdt(() -> {
            JTable lines = Swing.find(panel, "lines", JTable.class);
            lines.editCellAt(0, 2);
            ((javax.swing.JTextField) lines.getEditorComponent()).setText("7");
        });
        paintSales(panel, "p3-sales-qty-edit.png");
    }

    private static void seedSales(SalesFixture f) throws SQLException {
        TestDatabase.execute(f.database, "UPDATE book SET stock = 100");
        int third = f.books.add(new BookInput("9780000000035", "The Remarkably Long and Winding Title of a Very "
                + "Thorough Book About Everything", "Aiman Test", f.books.categories().get(0).id(), 2001,
                new BigDecimal("1234.50"), 50));
        int longName = f.customers.add(new CustomerInput(
                "Siti Binti Example Who Has an Exceptionally Long Name for the Layout Check", "+60 1234564", ""));
        for (int i = 1; i <= 16; i++) {
            List<SaleLineInput> lines = new ArrayList<>(List.of(new SaleLineInput(f.bookA, 1, new BigDecimal("10.50"))));
            if (i % 5 == 0) {
                lines.add(new SaleLineInput(third, 1, new BigDecimal("1234.50")));
                lines.add(new SaleLineInput(f.bookB, 2, new BigDecimal("3.00")));
            }
            int id = f.sales.save(i % 4 == 0 ? longName : 1 + i % 2, f.staff.id(), lines);
            if (i % 6 == 0) {
                f.sales.voidSale(id);
            }
        }
    }

    private static void paintSales(SalesPanel panel, String file) throws IOException {
        Swing.onEdt(() -> {
            JTable lines = Swing.find(panel, "lines", JTable.class);
            ((JScrollPane) lines.getParent().getParent()).setColumnHeaderView(lines.getTableHeader());
        });
        paint(panel, file);
    }
}
