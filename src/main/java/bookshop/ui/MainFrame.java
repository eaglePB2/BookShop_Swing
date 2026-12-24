package bookshop.ui;

import bookshop.db.BookStore;
import bookshop.db.CustomerStore;
import bookshop.db.Database;
import bookshop.model.Staff;
import java.awt.Image;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;

/** The window after login. Sales and Reports are filled in by later phases. */
final class MainFrame extends JFrame {

    MainFrame(Staff staff, Image icon, Database database) {
        super("Bookshop - " + staff.username());
        setIconImage(icon);
        CustomersPanel customers = new CustomersPanel(new CustomerStore(database));
        BooksPanel books = new BooksPanel(new BookStore(database));
        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Sales", new JPanel());
        tabs.addTab("Customers", customers);
        tabs.addTab("Books", books);
        tabs.addTab("Reports", new JPanel());
        // Other tabs may have changed the data since this one was last shown.
        tabs.addChangeListener(e -> {
            if (tabs.getSelectedComponent() instanceof CatalogPanel<?> panel) {
                panel.reload();
            }
        });
        customers.reload();
        books.reload();
        add(tabs);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1000, 650);
        setLocationRelativeTo(null);
    }
}
