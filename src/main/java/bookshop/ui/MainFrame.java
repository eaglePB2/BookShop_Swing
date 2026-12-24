package bookshop.ui;

import bookshop.db.BookStore;
import bookshop.db.CustomerStore;
import bookshop.db.Database;
import bookshop.model.Staff;
import java.awt.Image;
import javax.swing.JFrame;

/** The window after login. Sales and Reports are filled in by later phases. */
final class MainFrame extends JFrame {

    MainFrame(Staff staff, Image icon, Database database) {
        super("Bookshop - " + staff.username());
        setIconImage(icon);
        CustomersPanel customers = new CustomersPanel(new CustomerStore(database));
        BooksPanel books = new BooksPanel(new BookStore(database));
        add(new MainTabs(customers, books));
        customers.reload();
        books.reload();
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1000, 650);
        setLocationRelativeTo(null);
    }
}
