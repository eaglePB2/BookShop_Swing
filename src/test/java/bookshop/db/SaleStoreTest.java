package bookshop.db;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import bookshop.model.BookInput;
import bookshop.model.CustomerInput;
import bookshop.model.SaleLineInput;
import bookshop.model.SaleRow;
import bookshop.model.SaleSearch;
import bookshop.model.SaleSearch.Kind;
import bookshop.model.ValidationException;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SaleStoreTest {

    private Database database;
    private SaleStore store;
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
        store = new SaleStore(database);
        customer = customer("Aiman Test");
        bookA = book("9780000000011", "Book A", "10.50", 5);
        bookB = book("9780000000028", "Book B", "3.00", 5);
    }

    private int customer(String name) throws SQLException {
        return new CustomerStore(database).add(new CustomerInput(name, "+60 1234567", ""));
    }

    private int book(String isbn, String title, String price, int stock) throws SQLException {
        BookStore books = new BookStore(database);
        return books.add(new BookInput(isbn, title, "Siti Example", books.categories().get(0).id(), 2001,
                new BigDecimal(price), stock));
    }

    private static SaleLineInput line(int book, int quantity, String price) {
        return new SaleLineInput(book, quantity, new BigDecimal(price));
    }

    private int stock(int book) throws SQLException {
        return Integer.parseInt(TestDatabase.query(database, "SELECT stock FROM book WHERE id = " + book));
    }

    private String count(String table) throws SQLException {
        return TestDatabase.query(database, "SELECT count(*) FROM " + table);
    }

    private int sell(int book, int quantity) throws SQLException {
        return store.save(customer, staff, List.of(line(book, quantity, book == bookA ? "10.50" : "3.00")));
    }

    private List<Integer> ids(SaleSearch search) throws SQLException {
        return store.search(search).stream().map(SaleRow::id).toList();
    }

    private List<Integer> byName(String text) throws SQLException {
        return ids(new SaleSearch(Kind.NAME, text));
    }

    @Test
    void saveTakesStockAndTheTotalIsCalculated() throws SQLException {
        int id = store.save(customer, staff, List.of(line(bookB, 1, "3.00"), line(bookA, 2, "10.50")));

        assertEquals(3, stock(bookA));
        assertEquals(4, stock(bookB));
        SaleRow sale = store.search(SaleSearch.all()).get(0);
        assertEquals(id, sale.id());
        assertEquals(new BigDecimal("24.00"), sale.total());
        assertEquals("Book A x2, Book B x1", sale.details());
        assertFalse(sale.voided());
        assertEquals("10.50|3.00", TestDatabase.query(database,
                "SELECT string_agg(unit_price::text, '|' ORDER BY book_id) FROM sale_item"));
    }

    @Test
    void badInputIsRefusedBeforeAnySql() {
        assertThrows(ValidationException.class, () -> store.save(customer, staff, List.of()));
        assertThrows(ValidationException.class, () -> store.save(customer, staff, List.of(line(bookA, 0, "10.50"))));
        assertThrows(ValidationException.class,
                () -> store.save(customer, staff, List.of(line(bookA, 1, "10.50"), line(bookA, 1, "10.50"))));
    }

    private void assertRolledBack(Callable<?> bad, String... words) throws SQLException {
        SaleStore.SaleRefusedException refused = assertThrows(SaleStore.SaleRefusedException.class, bad::call);
        for (String word : words) {
            assertTrue(refused.getMessage().contains(word), refused.getMessage());
        }
        assertEquals(5, stock(bookA));
        assertEquals("0", count("sale"));
        assertEquals("0", count("sale_item"));
    }

    @Test
    void notEnoughStockRollsBackTheOtherLinesToo() throws SQLException {
        assertRolledBack(() -> store.save(customer, staff, List.of(line(bookA, 1, "10.50"), line(bookB, 6, "3.00"))),
                "Book B", "9780000000028", "only 5 left");
    }

    @Test
    void aChangedPriceRollsBackTheOtherLinesToo() throws SQLException {
        TestDatabase.execute(database, "UPDATE book SET price = 4.25 WHERE id = " + bookB);
        assertRolledBack(() -> store.save(customer, staff, List.of(line(bookA, 1, "10.50"), line(bookB, 1, "3.00"))),
                "Book B", "price changed to RM 4.25");
    }

    @Test
    void aRemovedBookRollsBackTheOtherLinesToo() throws SQLException {
        TestDatabase.execute(database, "UPDATE book SET active = false WHERE id = " + bookB);
        assertRolledBack(() -> store.save(customer, staff, List.of(line(bookA, 1, "10.50"), line(bookB, 1, "3.00"))),
                "Book B", "has been removed");
    }

    @Test
    void aRemovedCustomerRollsBackEverything() throws SQLException {
        TestDatabase.execute(database, "UPDATE customer SET active = false WHERE id = " + customer);
        assertRolledBack(() -> store.save(customer, staff, List.of(line(bookA, 1, "10.50"))), "customer", "removed");
    }

    @Test
    void twoSavesOfTheLastCopyMakeExactlyOneSale() throws Exception {
        TestDatabase.execute(database, "UPDATE book SET stock = 1 WHERE id = " + bookA);
        List<Object> outcomes = race(() -> sell(bookA, 1), () -> sell(bookA, 1));

        assertEquals(1, outcomes.stream().filter(o -> o instanceof Integer).count(), outcomes.toString());
        assertEquals(1, outcomes.stream().filter(o -> o instanceof SaleStore.SaleRefusedException).count());
        assertEquals(0, stock(bookA));
        assertEquals("1", count("sale"));
    }

    @Test
    void theSaleRecordsTheStaffMemberWhoMadeIt() throws SQLException {
        TestDatabase.execute(database, "INSERT INTO staff (username, password_hash) VALUES ('other', 'x')");
        int other = Integer.parseInt(TestDatabase.query(database, "SELECT id FROM staff WHERE username = 'other'"));
        store.save(customer, other, List.of(line(bookA, 1, "10.50")));

        assertEquals(String.valueOf(other), TestDatabase.query(database, "SELECT staff_id FROM sale"));
        assertEquals(1, Integer.parseInt(TestDatabase.query(database, "SELECT count(*) FROM staff WHERE id <> " + other)));
    }

    @Test
    void savesWithTheSameBooksInOppositeOrderBothSucceedWithoutDeadlock() throws Exception {
        TestDatabase.execute(database, "UPDATE book SET stock = 40");
        for (int round = 0; round < 10; round++) {
            List<Object> outcomes = race(
                    () -> store.save(customer, staff, List.of(line(bookA, 1, "10.50"), line(bookB, 1, "3.00"))),
                    () -> store.save(customer, staff, List.of(line(bookB, 1, "3.00"), line(bookA, 1, "10.50"))));
            assertEquals(2, outcomes.stream().filter(o -> o instanceof Integer).count(), outcomes.toString());
        }
        assertEquals(20, 40 - stock(bookA));
        assertEquals(20, 40 - stock(bookB));
        assertEquals("20", count("sale"));
    }

    @Test
    void oppositeOrderSavesOfTheLastCopiesLetOneWinAndRollTheOtherBackWholly() throws Exception {
        TestDatabase.execute(database, "UPDATE book SET stock = 1");
        List<Object> outcomes = race(
                () -> store.save(customer, staff, List.of(line(bookA, 1, "10.50"), line(bookB, 1, "3.00"))),
                () -> store.save(customer, staff, List.of(line(bookB, 1, "3.00"), line(bookA, 1, "10.50"))));

        assertEquals(1, outcomes.stream().filter(o -> o instanceof Integer).count(), outcomes.toString());
        assertEquals(1, outcomes.stream().filter(o -> o instanceof SaleStore.SaleRefusedException).count());
        assertEquals(0, stock(bookA));
        assertEquals(0, stock(bookB));
        assertEquals("1", count("sale"));
        assertEquals("2", count("sale_item"));
    }

    @Test
    void voidReturnsStockAndASecondVoidChangesNothing() throws SQLException {
        int id = store.save(customer, staff, List.of(line(bookA, 2, "10.50"), line(bookB, 3, "3.00")));

        assertTrue(store.voidSale(id));
        assertEquals(5, stock(bookA));
        assertEquals(5, stock(bookB));
        assertFalse(store.voidSale(id));
        assertEquals(5, stock(bookA));
        assertTrue(store.search(SaleSearch.all()).get(0).voided());
        assertThrows(RecordNotFoundException.class, () -> store.voidSale(id + 100));
    }

    @Test
    void twoConcurrentVoidsReturnTheStockOnce() throws Exception {
        int id = sell(bookA, 2);
        List<Object> outcomes = race(() -> store.voidSale(id), () -> store.voidSale(id));

        assertEquals(List.of(false, true), outcomes.stream().map(Object::toString).sorted()
                .map(Boolean::parseBoolean).toList());
        assertEquals(5, stock(bookA));
    }

    @Test
    void voidStillReturnsStockOfABookRemovedSince() throws SQLException {
        int id = sell(bookA, 2);
        TestDatabase.execute(database, "UPDATE book SET active = false WHERE id = " + bookA);

        assertTrue(store.voidSale(id));
        assertEquals(5, stock(bookA));
    }

    @Test
    void aLaterPriceChangeLeavesOldTotalsAlone() throws SQLException {
        sell(bookA, 2);
        TestDatabase.execute(database, "UPDATE book SET price = 99.00 WHERE id = " + bookA);

        assertEquals(new BigDecimal("21.00"), store.search(SaleSearch.all()).get(0).total());
    }

    @Test
    void searchByNameIgnoresCaseAndMatchesPartsAndTreatsSpecialCharactersLiterally() throws SQLException {
        int other = customer("Siti 100% Example_X");
        int first = sell(bookA, 1);
        int second = store.save(other, staff, List.of(line(bookB, 1, "3.00")));

        assertEquals(List.of(first), byName("aiMAN"));
        assertEquals(List.of(second), byName("100%"));
        assertEquals(List.of(second), byName("e_x"));
        assertEquals(List.of(second), byName("%"));
        assertEquals(List.of(second), byName("_"));
        assertEquals(List.of(), byName("0%E"));
        assertEquals(List.of(), byName("S_ti"));
        assertEquals(List.of(), byName("\\"));
    }

    @Test
    void searchByCustomerIdIsExactAndRefusesNonNumbers() throws SQLException {
        int other = customer("Siti Example");
        int first = sell(bookA, 1);
        int second = store.save(other, staff, List.of(line(bookB, 1, "3.00")));

        assertEquals(List.of(second), ids(new SaleSearch(Kind.CUSTOMER_ID, String.valueOf(other))));
        assertEquals(List.of(first), ids(new SaleSearch(Kind.CUSTOMER_ID, " " + customer + " ")));
        assertThrows(ValidationException.class, () -> ids(new SaleSearch(Kind.CUSTOMER_ID, "abc")));
        assertThrows(ValidationException.class, () -> ids(new SaleSearch(Kind.CUSTOMER_ID, "12345678901")));
    }

    @Test
    void searchByDateIsTheLocalDay() throws SQLException {
        int id = sell(bookA, 1);
        // The local noon of a fixed day, whatever this PC's zone is.
        java.time.ZonedDateTime noon = java.time.LocalDate.of(2026, 3, 9).atTime(12, 0)
                .atZone(java.time.ZoneId.systemDefault());
        TestDatabase.execute(database, "UPDATE sale SET sold_at = '" + noon.toOffsetDateTime() + "'");

        assertEquals(List.of(id), ids(new SaleSearch(Kind.DATE, "09/03/2026")));
        assertEquals(List.of(), ids(new SaleSearch(Kind.DATE, "08/03/2026")));
        assertEquals(List.of(), ids(new SaleSearch(Kind.DATE, "10/03/2026")));
        TestDatabase.execute(database, "UPDATE sale SET sold_at = '"
                + noon.toLocalDate().atStartOfDay(noon.getZone()).toOffsetDateTime() + "'");
        assertEquals(List.of(id), ids(new SaleSearch(Kind.DATE, "09/03/2026")));
        assertThrows(ValidationException.class, () -> ids(new SaleSearch(Kind.DATE, "31/02/2026")));
        assertThrows(ValidationException.class, () -> ids(new SaleSearch(Kind.DATE, "2026-03-09")));
    }

    @Test
    void blankListsEverythingNewestFirstIncludingVoidedAndRemoved() throws SQLException {
        int first = sell(bookA, 1);
        int second = sell(bookB, 1);
        int third = sell(bookA, 1);
        store.voidSale(second);
        TestDatabase.execute(database, "UPDATE customer SET active = false");
        TestDatabase.execute(database, "UPDATE book SET active = false");

        for (Kind kind : Kind.values()) {
            assertEquals(List.of(third, second, first), ids(new SaleSearch(kind, "  ")));
        }
        List<SaleRow> rows = store.search(SaleSearch.all());
        assertEquals(List.of(false, true, false), rows.stream().map(SaleRow::voided).toList());
        assertEquals("Aiman Test", rows.get(0).customerName());
    }

    /** Runs both at once, released together; returns each outcome (the value or the exception) in any order. */
    private static List<Object> race(Callable<?> one, Callable<?> two) throws Exception {
        CountDownLatch gate = new CountDownLatch(1);
        try (ExecutorService threads = Executors.newFixedThreadPool(2)) {
            List<Future<Object>> futures = new ArrayList<>();
            for (Callable<?> work : List.of(one, two)) {
                futures.add(threads.submit(() -> {
                    gate.await();
                    try {
                        return work.call();
                    } catch (Exception e) {
                        return e;
                    }
                }));
            }
            gate.countDown();
            List<Object> outcomes = new ArrayList<>();
            for (Future<Object> future : futures) {
                outcomes.add(future.get(20, TimeUnit.SECONDS));
            }
            return outcomes;
        }
    }
}
