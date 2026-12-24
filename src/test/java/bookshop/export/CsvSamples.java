package bookshop.export;

import bookshop.db.BookStore;
import bookshop.db.CustomerStore;
import bookshop.db.Database;
import bookshop.db.ReportStore;
import bookshop.db.SaleStore;
import bookshop.db.TestDatabase;
import bookshop.model.BookInput;
import bookshop.model.CustomerInput;
import bookshop.model.SaleLineInput;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Writes sample exports to docs/qa/p4-samples (git-ignored) to open in Excel. Not in the default run, like
 * PanelSnapshots: its name does not end in Test. Run it with {@code -Dtest=CsvSamples}.
 */
class CsvSamples {

    private static final Path OUT = Path.of("docs", "qa", "p4-samples");

    private static void save(String name, CsvExport.Table table) {
        CsvFile.write(OUT.resolve(name), table.header(), table.rows());
    }

    @Test
    void writeSamples() throws Exception {
        Files.createDirectories(OUT);
        Database database = TestDatabase.fresh();
        TestDatabase.execute(database, "INSERT INTO category (name) VALUES ('Fiction')");
        TestDatabase.execute(database, "INSERT INTO staff (username, password_hash) VALUES ('tester', 'x')");
        int staff = Integer.parseInt(TestDatabase.query(database, "SELECT id FROM staff"));
        BookStore books = new BookStore(database);
        CustomerStore customers = new CustomerStore(database);
        int fiction = books.categories().get(0).id();

        int plain = books.add(new BookInput("9780000000011", "Plain Title", "Siti Example", fiction, 2001, new BigDecimal("10.5"), 5));
        int comma = books.add(new BookInput("9780000000028", "Title, with a comma", "Siti Example", fiction, 2005, new BigDecimal("1234.5"), 2));
        int chinese = books.add(new BookInput("9780000000035", "\u4e09\u4f53", "\u5218\u6148\u6b23", fiction, 2008, new BigDecimal("39.9"), 7));

        int aiman = customers.add(new CustomerInput("Aiman Test", "+60 123456789", "Said \"hello\", twice"));
        int buyer = customers.add(new CustomerInput("=Test Buyer", "+60 123456789", ""));
        int chen = customers.add(new CustomerInput("\u9648\u5927\u6587", "", "\u5e38\u5ba2"));
        TestDatabase.insertCustomer(database, "Old Phone Country", "+99 123456789", "");
        TestDatabase.insertCustomer(database, "Old Phone Text", "=call me", "");

        SaleStore sales = new SaleStore(database);
        sales.save(aiman, staff, List.of(new SaleLineInput(plain, 2, new BigDecimal("10.50")),
                new SaleLineInput(comma, 1, new BigDecimal("1234.50"))));
        sales.save(buyer, staff, List.of(new SaleLineInput(chinese, 1, new BigDecimal("39.90"))));
        int voided = sales.save(chen, staff, List.of(new SaleLineInput(plain, 1, new BigDecimal("10.50"))));
        sales.voidSale(voided);

        save("books.csv", CsvExport.books(books.search("")));
        save("customers.csv", CsvExport.customers(customers.search("")));
        LocalDate today = LocalDate.now();
        save("sales.csv", CsvExport.sales(new ReportStore(database).saleLines(today.minusDays(1), today.plusDays(1))));
    }
}
