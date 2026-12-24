package bookshop.ui;

import bookshop.db.BookStore;
import bookshop.db.CustomerStore;
import bookshop.db.Database;
import bookshop.db.SaleStore;
import bookshop.model.Staff;
import java.awt.Image;
import javax.swing.JFrame;

/** The window after login. Reports is filled in by a later phase. */
final class MainFrame extends JFrame {

    MainFrame(Staff staff, Image icon, Database database) {
        super("Bookshop - " + staff.username());
        setIconImage(icon);
        CustomerStore customerStore = new CustomerStore(database);
        BookStore bookStore = new BookStore(database);
        CustomersPanel customers = new CustomersPanel(customerStore);
        BooksPanel books = new BooksPanel(bookStore);
        SalesPanel sales = new SalesPanel(new SaleStore(database), customerStore, bookStore, staff);
        add(new MainTabs(sales, customers, books));
        sales.reload();
        customers.reload();
        books.reload();
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1000, 650);
        setLocationRelativeTo(null);
        ScreenChange.relayout(this);
    }
}
