package bookshop.db;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import bookshop.model.ImportReport;
import java.sql.SQLException;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ImporterTest {

    private Database database;

    @BeforeEach
    void setUp() throws SQLException {
        database = TestDatabase.fresh();
    }

    @Test
    void importsBundledFilesOnceWithStockInRange() throws SQLException {
        assertEquals(new ImportReport(10, 5, List.of()), Importer.importIfEmpty(database));
        String stock = "SELECT string_agg(stock::text, ',' ORDER BY id) FROM book";
        String before = TestDatabase.query(database, stock);

        assertEquals(new ImportReport(0, 0, List.of()), Importer.importIfEmpty(database));

        assertEquals("10", TestDatabase.query(database, "SELECT count(*) FROM category"));
        assertEquals("5", TestDatabase.query(database, "SELECT count(*) FROM book"));
        assertEquals(before, TestDatabase.query(database, stock));
        assertEquals("true", TestDatabase.query(database,
                "SELECT (bool_and(stock BETWEEN 5 AND 50))::text FROM book"));
    }

    @Test
    void reportsEveryLineItSkips() throws SQLException {
        String books = """
                111 | Good | Author | Fiction | 2000 | RM 1.50

                not a book
                222 | No price | Author | Fiction | 2000 | 1.50
                111 | Again | Author | Fiction | 2000 | RM 1.50
                333 | Elsewhere | Author | Poetry | 2000 | RM 1.50
                """;

        ImportReport report = Importer.importIfEmpty(database, "\uFEFFFiction\n\nFiction\n", books);

        assertEquals(1, report.categories());
        assertEquals(1, report.books());
        List<String> expected = List.of("categories.txt line 3", "records.txt line 3",
                "records.txt line 4", "records.txt line 5", "records.txt line 6");
        assertEquals(expected.size(), report.problems().size());
        for (int i = 0; i < expected.size(); i++) {
            assertTrue(report.problems().get(i).startsWith(expected.get(i)), report.problems().get(i));
        }
    }
}
