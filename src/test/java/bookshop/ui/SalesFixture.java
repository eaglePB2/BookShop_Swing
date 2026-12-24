package bookshop.ui;

import bookshop.db.BookStore;
import bookshop.db.CustomerStore;
import bookshop.db.Database;
import bookshop.db.SaleStore;
import bookshop.db.TestDatabase;
import bookshop.model.BookInput;
import bookshop.model.CustomerInput;
import bookshop.model.Staff;
import java.math.BigDecimal;
import java.sql.SQLException;

/** A test database with one staff member, customers "Aiman Test" and "Siti Example", and two books of 5 copies. */
final class SalesFixture {

    final Database database;
    final SaleStore sales;
    final CustomerStore customers;
    final BookStore books;
    final Staff staff;
    final int bookA;
    final int bookB;

    SalesFixture() throws SQLException {
        database = TestDatabase.fresh();
        TestDatabase.execute(database, "INSERT INTO category (name) VALUES ('Fiction')");
        TestDatabase.execute(database, "INSERT INTO staff (username, password_hash) VALUES ('tester', 'x')");
        staff = new Staff(Integer.parseInt(TestDatabase.query(database, "SELECT id FROM staff")), "tester");
        sales = new SaleStore(database);
        customers = new CustomerStore(database);
        books = new BookStore(database);
        customers.add(new CustomerInput("Aiman Test", "+60 1234567", ""));
        customers.add(new CustomerInput("Siti Example", "+60 1234568", ""));
        bookA = book("9780000000011", "Book A", "10.50");
        bookB = book("9780000000028", "Book B", "3.00");
    }

    private int book(String isbn, String title, String price) throws SQLException {
        return books.add(new BookInput(isbn, title, "Siti Example", books.categories().get(0).id(), 2001,
                new BigDecimal(price), 5));
    }

    SalesPanel panel(FakePrompts prompts) {
        SalesPanel panel = Swing.onEdt(() -> new SalesPanel(sales, customers, books, staff));
        panel.prompts = prompts;
        return panel;
    }

    String query(String sql) throws SQLException {
        return TestDatabase.query(database, sql);
    }
}
