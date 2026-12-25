package bookshop.ui;

import static org.junit.jupiter.api.Assertions.assertTrue;

import bookshop.db.ReportStore;
import java.awt.Component;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javax.imageio.ImageIO;
import javax.swing.AbstractButton;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.UIManager;
import org.junit.jupiter.api.Test;

/**
 * Paints the whole tabbed window with a typing mistake showing on each tab to docs/qa/p7-*.png (git-ignored),
 * Windows look and feel, at 1000 px wide; the longest message once more at 800 px.
 */
class MessageSnapshots {

    private static final Path OUT = Path.of("docs", "qa");
    private static final String LONG_TITLE =
            "The Remarkably Long and Winding Title of a Very Thorough Book About Everything and More";

    /** One picture: the tab, the file name, and what the user does to get the mistake. */
    private record Shot(String file, WorkPanel panel, Runnable makeMistake) {
    }

    private MainTabs tabs;
    private SalesFixture f;
    private BooksPanel books;
    private CustomersPanel customers;
    private SalesPanel sales;
    private ReportsPanel reports;

    private void paint(WorkPanel panel, String file, int width) throws IOException {
        BufferedImage image = new BufferedImage(width, 650, BufferedImage.TYPE_INT_RGB);
        Swing.onEdt(() -> tabs.setSelectedComponent(panel));
        Swing.settle(panel);
        Swing.onEdt(() -> {
            tabs.setSize(width, 650);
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

    private void click(WorkPanel p, String button) {
        Swing.click(p, button);
    }

    private void paintAll() throws Exception {
        f = new SalesFixture();
        int category = f.books.categories().get(0).id();
        f.books.add(new bookshop.model.BookInput("9782222", LONG_TITLE, "Siti Example", category, 2001,
                new java.math.BigDecimal("5.00"), 3));
        f.books.add(new bookshop.model.BookInput("9781111", "A removed book with a long title of its own, "
                + "longer than any heading should have to show", "Siti Example", category, 2001,
                new java.math.BigDecimal("5.00"), 3));
        f.books.deactivate(Integer.parseInt(f.query("SELECT id FROM book WHERE isbn = '9781111'")));
        FakePrompts prompts = new FakePrompts();
        sales = f.panel(prompts);
        customers = Swing.onEdt(() -> new CustomersPanel(f.customers));
        books = Swing.onEdt(() -> new BooksPanel(f.books));
        reports = Swing.onEdt(() -> new ReportsPanel(new ReportStore(f.database), f.books, f.customers));
        for (WorkPanel p : List.of(customers, books, reports)) {
            p.prompts = prompts;
        }
        tabs = Swing.onEdt(() -> new MainTabs(sales, customers, books, reports));
        for (WorkPanel p : List.of(sales, customers, books, reports)) {
            Swing.onEdt(p::reload);
            Swing.settle(p);
        }
        List<Shot> shots = List.of(
                new Shot("p7-books-price.png", books, this::booksPrice),
                new Shot("p7-customers-phone.png", customers, this::customersPhone),
                new Shot("p7-sales-search.png", sales, this::salesSearch),
                new Shot("p7-sales-quantity.png", sales, this::salesQuantity),
                new Shot("p7-reports-date.png", reports, this::reportsDate),
                new Shot("p7-reports-limit.png", reports, this::reportsLimit));
        Shot longest = null;
        int most = 0;
        for (Shot shot : shots) {
            shot.makeMistake().run();
            String message = Swing.onEdt(() -> spotText(shot.panel()));
            assertTrue(!message.isEmpty(), shot.file());
            paint(shot.panel(), shot.file(), 1000);
            if (message.length() > most) {
                most = message.length();
                longest = shot;
            }
        }
        longest.makeMistake().run();
        paint(longest.panel(), longest.file().replace(".png", "-800.png"), 800);
        editLongTitle();
        for (WorkPanel p : List.of(sales, customers, books, reports)) {
            Swing.settle(p);
        }
    }

    /** Books editing a very long title at 800 px, first without and then with the longest message. */
    private void editLongTitle() throws IOException {
        Swing.click(books, "new");
        int row = Swing.onEdt(() -> {
            JTable table = Swing.find(books, "table", JTable.class);
            for (int i = 0; i < table.getRowCount(); i++) {
                if (LONG_TITLE.equals(table.getValueAt(i, 1))) {
                    return i;
                }
            }
            throw new IllegalStateException("no long title row");
        });
        Swing.selectRow(books, row);
        paint(books, "p7-books-long-title-800.png", 800);
        Swing.type(books, "isbn", "9781111");
        Swing.click(books, "save");
        paint(books, "p7-books-long-title-message-800.png", 800);
    }

    private static String spotText(WorkPanel panel) {
        StringBuilder text = new StringBuilder();
        append(panel, text);
        return text.toString();
    }

    private static void append(java.awt.Container root, StringBuilder text) {
        for (Component c : root.getComponents()) {
            if (c instanceof javax.swing.JTextArea area && PageMessages.isSpot(area)) {
                text.append(area.getText());
            }
            if (c instanceof java.awt.Container inner) {
                append(inner, text);
            }
        }
    }

    private void booksPrice() {
        Swing.type(books, "isbn", "9783333");
        Swing.type(books, "title", "Night Garden");
        Swing.type(books, "author", "Aiman Test");
        Swing.type(books, "year", "2010");
        Swing.type(books, "price", "1.234");
        click(books, "save");
    }

    private void customersPhone() {
        Swing.type(customers, "name", "Siti Example");
        Swing.onEdt(() -> Swing.find(customers, "phone", JTextField.class).replaceSelection("+99 123456789"));
        Swing.onEdt(() -> { });
    }

    private void salesSearch() {
        Swing.onEdt(() -> Swing.find(sales, "byDate", AbstractButton.class).setSelected(true));
        Swing.search(sales, "yesterday");
    }

    private void salesQuantity() {
        Swing.type(sales, "bookFilter", "9780000000011");
        Swing.type(sales, "quantity", "9");
        click(sales, "addLine");
    }

    private void reportsDate() {
        Swing.type(reports, "from", "31/02/2026");
        click(reports, "find");
    }

    private void reportsLimit() {
        Swing.type(reports, "from", "01/01/2026");
        Swing.type(reports, "limit", "-1");
        click(reports, "find");
    }
}
