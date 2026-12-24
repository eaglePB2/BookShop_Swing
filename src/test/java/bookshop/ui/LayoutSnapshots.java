package bookshop.ui;

import bookshop.db.ReportStore;
import bookshop.model.BookInput;
import bookshop.model.CustomerInput;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import javax.swing.JComponent;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.UIManager;
import org.junit.jupiter.api.Test;

/** Paints the whole tabbed window at 1000 x 650 to docs/qa/p5-*.png (git-ignored), Windows look and feel. */
class LayoutSnapshots {

    private static final Path OUT = Path.of("docs", "qa");

    private MainTabs tabs;

    private void paint(JComponent panel, String file) throws IOException {
        paint(panel, file, 984);
    }

    private void paint(JComponent panel, String file, int width) throws IOException {
        BufferedImage image = new BufferedImage(width, 611, BufferedImage.TYPE_INT_RGB);
        Swing.onEdt(() -> {
            tabs.setSize(width, 611);
            tabs.setSelectedComponent(panel);
            JTable table = Swing.find(panel, "table", JTable.class);
            ((JScrollPane) table.getParent().getParent()).setColumnHeaderView(table.getTableHeader());
            Swing.layoutAll(tabs);
            Swing.layoutAll(tabs);
            Graphics2D g = image.createGraphics();
            tabs.paint(g);
            g.dispose();
        });
        Files.createDirectories(OUT);
        ImageIO.write(image, "png", OUT.resolve(file).toFile());
    }

    @Test
    void windows() throws Exception {
        String previous = UIManager.getLookAndFeel().getClass().getName();
        UIManager.setLookAndFeel("com.sun.java.swing.plaf.windows.WindowsLookAndFeel");
        try {
            paintAll();
        } finally {
            UIManager.setLookAndFeel(previous);
        }
    }

    /** Every named control is showing and ends inside the panel width (less the tab border). */
    private static void assertWithin(JComponent panel, int width, String... names) {
        for (String name : names) {
            java.awt.Component c = Swing.find(panel, name, java.awt.Component.class);
            java.awt.Point at = Swing.onEdt(() -> javax.swing.SwingUtilities.convertPoint(c.getParent(), c.getX(), c.getY(), panel));
            org.junit.jupiter.api.Assertions.assertTrue(c.isVisible() && at.x + c.getWidth() <= width, name + " is cut off");
        }
    }

    private void paintAll() throws Exception {
        SalesFixture f = new SalesFixture();
        for (int i = 1; i <= 12; i++) {
            String title = i == 3 ? "The Remarkably Long and Winding Title of a Very Thorough Book About Everything"
                    : "Sample Book " + i;
            f.books.add(new BookInput("97800000000" + (40 + i), title, "Aiman Test", f.books.categories().get(0).id(),
                    1990 + i, new BigDecimal(i * 7 + ".90"), i * 13 % 60));
            String who = i % 2 == 0 ? "Siti Example " + i : "Aiman Test " + i;
            if (i == 3) {
                bookshop.db.TestDatabase.insertCustomer(f.database, who, "call after 5, ask for Aiman", "");
            } else {
                f.customers.add(new CustomerInput(who, "+60 12345" + (1000 + i), i == 2 ? "Prefers email. Orders "
                        + "science titles every month and asks for the newest editions before they reach the shelf." : ""));
            }
        }
        SalesPanel sales = f.panel(new FakePrompts());
        CustomersPanel customers = Swing.onEdt(() -> new CustomersPanel(f.customers));
        BooksPanel books = Swing.onEdt(() -> new BooksPanel(f.books));
        ReportsPanel reports = Swing.onEdt(() -> new ReportsPanel(new ReportStore(f.database), f.books, f.customers));
        tabs = Swing.onEdt(() -> new MainTabs(sales, customers, books, reports));
        for (JComponent panel : new JComponent[] {sales, customers, books, reports}) {
            Swing.onEdt(((Reloadable) panel)::reload);
            Swing.settle(panel);
        }
        paint(books, "p5-books-adding.png");
        Swing.selectRow(books, 2);
        paint(books, "p5-books-editing.png");
        paint(customers, "p5-customers-adding.png");
        Swing.selectRow(customers, 1);
        paint(customers, "p5-customers-editing.png");
        int old = Swing.onEdt(() -> {
            JTable table = Swing.find(customers, "table", JTable.class);
            for (int i = 0; i < table.getRowCount(); i++) {
                if (table.getValueAt(i, 2).toString().startsWith("call")) {
                    return i;
                }
            }
            return 0;
        });
        Swing.selectRow(customers, old);
        paint(customers, "p5-customers-old-phone.png");
        paint(sales, "p5-sales.png");
        paint(reports, "p5-reports.png");
        Swing.settle(reports);
        paint(reports, "p6-reports.png");
        paint(reports, "p6-reports-narrow.png", 800);
        assertWithin(reports, 800 - 40, "from", "to", "find", "today", "thisMonth", "lastMonth", "exportSales");
        for (JComponent panel : new JComponent[] {sales, customers, books, reports}) {
            Swing.settle(panel);
        }
    }
}
