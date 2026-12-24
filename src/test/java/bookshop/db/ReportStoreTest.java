package bookshop.db;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import bookshop.db.ReportStore.LowStockRow;
import bookshop.db.ReportStore.SaleLine;
import bookshop.db.ReportStore.Totals;
import bookshop.model.BookInput;
import bookshop.model.CustomerInput;
import bookshop.model.SaleLineInput;
import bookshop.model.ValidationException;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ReportStoreTest {

    private static final LocalDate FROM = LocalDate.of(2026, 3, 9);
    private static final LocalDate TO = LocalDate.of(2026, 3, 11);

    private Database database;
    private ReportStore reports;
    private SaleStore sales;
    private BookStore books;
    private int staff;
    private int customer;
    private int bookA;
    private int bookB;

    @BeforeEach
    void setUp() throws SQLException {
        database = TestDatabase.fresh();
        TestDatabase.execute(database, "INSERT INTO category (name) VALUES ('Fiction')");
        TestDatabase.execute(database, "INSERT INTO staff (username, password_hash) VALUES ('tester', 'x')");
        staff = Integer.parseInt(TestDatabase.query(database, "SELECT id FROM staff"));
        reports = new ReportStore(database);
        sales = new SaleStore(database);
        books = new BookStore(database);
        customer = new CustomerStore(database).add(new CustomerInput("Test Customer", "+60 1234567", ""));
        bookA = book("9780000000011", "Book A", "10.50", 50);
        bookB = book("9780000000028", "Book B", "3.00", 50);
    }

    private int book(String isbn, String title, String price, int stock) throws SQLException {
        return books.add(new BookInput(isbn, title, "Siti Example", books.categories().get(0).id(), 2001,
                new BigDecimal(price), stock));
    }

    /** Sells one of the book, then moves the sale to the given local day and time. */
    private int sellAt(int book, int quantity, String price, LocalDate day, LocalTime time) throws SQLException {
        int id = sales.save(customer, staff, List.of(new SaleLineInput(book, quantity, new BigDecimal(price))));
        TestDatabase.execute(database, "UPDATE sale SET sold_at = '"
                + day.atTime(time).atZone(ZoneId.systemDefault()).toOffsetDateTime() + "' WHERE id = " + id);
        return id;
    }

    @Test
    void bothEndDaysAreWholeAndOutsideMomentsAreNot() throws SQLException {
        sellAt(bookA, 1, "10.50", FROM.minusDays(1), LocalTime.of(23, 59));
        sellAt(bookA, 1, "10.50", FROM, LocalTime.of(0, 0));
        sellAt(bookB, 2, "3.00", TO, LocalTime.of(23, 59));
        sellAt(bookA, 1, "10.50", TO.plusDays(1), LocalTime.of(0, 0));

        assertEquals(new Totals(2, 3, new BigDecimal("16.50")), reports.totals(FROM, TO));
    }

    @Test
    void voidedSalesAreLeftOutAndEmptyIsZero() throws SQLException {
        assertEquals(new Totals(0, 0, new BigDecimal("0.00")), reports.totals(FROM, TO));
        int voided = sellAt(bookA, 1, "10.50", FROM, LocalTime.NOON);
        sellAt(bookB, 1, "3.00", FROM, LocalTime.NOON);
        sales.voidSale(voided);
        assertEquals(new Totals(1, 1, new BigDecimal("3.00")), reports.totals(FROM, TO));
    }

    @Test
    void oldPricesAreKeptAfterAPriceChange() throws SQLException {
        sellAt(bookA, 2, "10.50", FROM, LocalTime.NOON);
        TestDatabase.execute(database, "UPDATE book SET price = 99.00");
        assertEquals(new BigDecimal("21.00"), reports.totals(FROM, TO).amount());
    }

    @Test
    void removedBookAndCustomerStillCount() throws SQLException {
        sellAt(bookA, 1, "10.50", FROM, LocalTime.NOON);
        TestDatabase.execute(database, "UPDATE book SET active = false");
        TestDatabase.execute(database, "UPDATE customer SET active = false");
        assertEquals(new Totals(1, 1, new BigDecimal("10.50")), reports.totals(FROM, TO));
        assertEquals(1, reports.saleLines(FROM, TO).size());
    }

    @Test
    void badRangeNamesFrom() {
        ValidationException e = assertThrows(ValidationException.class, () -> reports.totals(TO, FROM));
        assertEquals("from", e.field());
        assertThrows(ValidationException.class, () -> reports.saleLines(TO, FROM));
    }

    @Test
    void lowStockIncludesTheLimitAndOrdersByStockThenTitle() throws SQLException {
        book("9780000000035", "Zed", "1.00", 2);
        book("9780000000042", "Alpha", "1.00", 2);
        book("9780000000059", "Over", "1.00", 3);
        book("9780000000066", "Gone", "1.00", 0);
        TestDatabase.execute(database, "UPDATE book SET active = false WHERE title = 'Gone'");
        book("9780000000073", "None", "1.00", 0);

        List<LowStockRow> rows = reports.lowStock(2);
        assertEquals(List.of("None", "Alpha", "Zed"), rows.stream().map(LowStockRow::title).toList());
        assertEquals(new LowStockRow("9780000000073", "None", "Siti Example", "Fiction", 0), rows.get(0));
        assertEquals(List.of("None"), reports.lowStock(0).stream().map(LowStockRow::title).toList());
    }

    @Test
    void limitIsAWholeNumberZeroOrMore() throws SQLException {
        assertEquals(0, ReportStore.parseLimit(" 0 "));
        assertEquals(999999999, ReportStore.parseLimit("999999999"));
        for (String bad : new String[] {"-1", "abc", "", "1.5", "1000000000", "1 2", "+3"}) {
            assertEquals("limit", assertThrows(ValidationException.class, () -> ReportStore.parseLimit(bad)).field());
        }
        assertEquals("limit", assertThrows(ValidationException.class, () -> reports.lowStock(-1)).field());
    }

    @Test
    void saleLinesAreOnePerBookInOrderWithStaffAndVoided() throws SQLException {
        int first = sales.save(customer, staff, List.of(new SaleLineInput(bookB, 2, new BigDecimal("3.00")),
                new SaleLineInput(bookA, 1, new BigDecimal("10.50"))));
        TestDatabase.execute(database, "UPDATE sale SET sold_at = '"
                + FROM.atTime(9, 0).atZone(ZoneId.systemDefault()).toOffsetDateTime() + "' WHERE id = " + first);
        int second = sellAt(bookA, 1, "10.50", FROM, LocalTime.of(10, 0));
        sellAt(bookA, 1, "10.50", TO.plusDays(1), LocalTime.of(0, 0));
        sales.voidSale(second);
        TestDatabase.execute(database, "UPDATE customer SET active = false");
        TestDatabase.execute(database, "UPDATE book SET active = false WHERE id = " + bookB);

        List<SaleLine> lines = reports.saleLines(FROM, TO);
        assertEquals(3, lines.size());
        assertEquals(List.of(first, first, second), lines.stream().map(SaleLine::saleId).toList());
        assertEquals(List.of("Book A", "Book B", "Book A"), lines.stream().map(SaleLine::title).toList());
        assertEquals(List.of(false, false, true), lines.stream().map(SaleLine::voided).toList());
        assertEquals("tester", lines.get(0).staffUsername());
        assertEquals("Test Customer", lines.get(1).customerName());
        assertEquals(new BigDecimal("3.00"), lines.get(1).unitPrice());
        assertEquals(FROM.atTime(9, 0).atZone(ZoneId.systemDefault()).toInstant(), lines.get(0).soldAt().toInstant());
    }
}
