package bookshop.export;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import bookshop.db.ReportStore.SaleLine;
import bookshop.model.Book;
import bookshop.model.Customer;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.AccessDeniedException;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CsvFileTest {

    @TempDir
    Path dir;

    private static String text(Path file) throws IOException {
        byte[] bytes = Files.readAllBytes(file);
        assertEquals(0xEF, bytes[0] & 0xFF);
        assertEquals(0xBB, bytes[1] & 0xFF);
        assertEquals(0xBF, bytes[2] & 0xFF);
        return new String(bytes, 3, bytes.length - 3, StandardCharsets.UTF_8);
    }

    @Test
    void quotesOnlyWhenNeeded() {
        assertEquals("plain", CsvFile.cell("plain"));
        assertEquals("\"a,b\"", CsvFile.cell("a,b"));
        assertEquals("\"say \"\"hi\"\"\"", CsvFile.cell("say \"hi\""));
        assertEquals("\"a\r\nb\"", CsvFile.cell("a\r\nb"));
        assertEquals("\"a\nb\"", CsvFile.cell("a\nb"));
        assertEquals("", CsvFile.cell(null));
        assertEquals("測試書名", CsvFile.cell("測試書名"));
        assertEquals("9780000000011", CsvFile.cell("9780000000011"));
    }

    @Test
    void everyFormulaStartGetsAnApostrophe() {
        for (String start : new String[] {"=", "+", "-", "@", "\t", "\r"}) {
            String cell = CsvFile.cell(start + "1+1");
            assertTrue(cell.startsWith("'" + start) || cell.startsWith("\"'" + start), cell);
        }
        assertEquals("'=1+1", CsvFile.cell("=1+1"));
        assertEquals("'-5", CsvFile.cell("-5"));
        assertEquals("'\t1", CsvFile.cell("\t1"));
        assertEquals("a=b", CsvFile.cell("a=b"));
        assertEquals("012-345", CsvFile.cell("012-345"));
    }

    @Test
    void phoneColumnKeepsStoredNumbersAndProtectsOldOnes() {
        assertEquals("+60 123456789", CsvFile.phoneCell("+60 123456789"));
        assertEquals("'+99 123456789", CsvFile.phoneCell("+99 123456789"));
        assertEquals("'=1+1", CsvFile.phoneCell("=1+1"));
        assertEquals("'-5", CsvFile.phoneCell("-5"));
        assertEquals("012-345", CsvFile.phoneCell("012-345"));
        assertEquals("", CsvFile.phoneCell(""));
        assertEquals("'+60 123456789", CsvFile.cell("+60 123456789"));
    }

    @Test
    void numbersAndDatesAndNames() {
        assertEquals("1234.50", CsvFile.money(new BigDecimal("1234.50")));
        assertEquals("5.00", CsvFile.money(new BigDecimal("5.00")));
        OffsetDateTime time = LocalDate.of(2026, 3, 9).atTime(14, 5).atZone(ZoneId.systemDefault()).toOffsetDateTime();
        assertEquals("2026-03-09 14:05", CsvFile.when(time));
        assertEquals("books-2026-12-25.csv", CsvFile.suggestedName("books", LocalDate.of(2026, 12, 25)));
        assertEquals("a.csv", CsvFile.withCsvExtension("a"));
        assertEquals("a.CSV", CsvFile.withCsvExtension("a.CSV"));
    }

    @Test
    void writesBomCrlfAndChineseText() throws IOException {
        Path file = dir.resolve("out.csv");
        int count = CsvFile.write(file, List.of("A", "B"), List.of(List.of("測試書名", CsvFile.cell("x,y")), List.of("2", "3")));
        assertEquals(2, count);
        assertEquals("A,B\r\n測試書名,\"x,y\"\r\n2,3\r\n", text(file));
    }

    @Test
    void emptyRowsStillWriteTheHeader() throws IOException {
        Path file = dir.resolve("out.csv");
        assertEquals(0, CsvFile.write(file, List.of("A"), List.of()));
        assertEquals("A\r\n", text(file));
    }

    @Test
    void replacesAnExistingFileAndLeavesNoTemp() throws IOException {
        Path file = dir.resolve("out.csv");
        Files.writeString(file, "old");
        CsvFile.write(file, List.of("A"), List.of(List.of("new")));
        assertEquals("A\r\nnew\r\n", text(file));
        try (Stream<Path> files = Files.list(dir)) {
            assertEquals(List.of(file), files.toList());
        }
    }

    @Test
    void failureLeavesOldContentAndNoTemp() throws IOException {
        Path target = dir.resolve("out.csv");
        Files.createDirectory(target);
        Path inner = target.resolve("keep.txt");
        Files.writeString(inner, "old");
        assertThrows(CsvWriteException.class, () -> CsvFile.write(target, List.of("A"), List.of(List.of("new"))));
        assertEquals("old", Files.readString(inner));
        try (Stream<Path> files = Files.list(dir)) {
            assertEquals(List.of(target), files.toList());
        }
    }

    @Test
    void missingFolderIsReportedPlainly() {
        CsvWriteException e = assertThrows(CsvWriteException.class,
                () -> CsvFile.write(dir.resolve("no/such/out.csv"), List.of("A"), List.of()));
        assertTrue(e.getMessage().startsWith("The file could not be saved: "));
    }

    private static final String DENIED = "The file could not be replaced. It may be open in another program "
            + "(such as Excel), marked read-only, or in a folder you are not allowed to write to.";

    @Test
    void sharingViolationGetsTheExcelMessageAndAccessDeniedTheHonestOne() {
        String excel = "The file is open in another program, probably Excel. Close it and try again.";
        assertEquals(excel, CsvFile.explain(new FileSystemException("x", null,
                "The process cannot access the file because it is being used by another process")).getMessage());
        assertEquals(excel, CsvFile.explain(new FileSystemException("x", null, "Sharing violation")).getMessage());
        assertEquals(DENIED, CsvFile.explain(new AccessDeniedException("x")).getMessage());
        assertEquals("The file could not be saved: disk full", CsvFile.explain(new IOException("disk full")).getMessage());
    }

    /** On Windows a file held open and a read-only file both give AccessDeniedException (probed), so one message. */
    @Test
    void aFileOpenInAnotherProgramIsLeftWholeWithTheHonestMessage() throws Exception {
        Assumptions.assumeTrue(HeldFile.available(), "needs Windows with PowerShell");
        Path file = dir.resolve("locked.csv");
        Files.writeString(file, "old");
        try (HeldFile held = HeldFile.hold(file, dir.resolve("ready.marker"))) {
            CsvWriteException e = assertThrows(CsvWriteException.class,
                    () -> CsvFile.write(file, List.of("A"), List.of(List.of("new"))));
            assertEquals(DENIED, e.getMessage());
        }
        assertEquals("old", Files.readString(file));
        try (Stream<Path> files = Files.list(dir)) {
            assertEquals(List.of(), files.filter(p -> p.toString().endsWith(".tmp")).toList());
        }
    }

    @Test
    void aReadOnlyFileIsLeftWholeWithTheHonestMessage() throws Exception {
        Assumptions.assumeTrue(System.getProperty("os.name").contains("Windows"), "DOS attribute");
        Path file = dir.resolve("ro.csv");
        Files.writeString(file, "old");
        Files.setAttribute(file, "dos:readonly", true);
        try {
            CsvWriteException e = assertThrows(CsvWriteException.class,
                    () -> CsvFile.write(file, List.of("A"), List.of(List.of("new"))));
            assertEquals(DENIED, e.getMessage());
            assertEquals("old", Files.readString(file));
        } finally {
            Files.setAttribute(file, "dos:readonly", false);
        }
    }

    @Test
    void withoutPermissionToReplaceAFileThatAppearedIsNeverReplaced() throws IOException {
        Path file = dir.resolve("out.csv");
        Files.writeString(file, "someone else");
        CsvWriteException e = assertThrows(CsvWriteException.class,
                () -> CsvFile.write(file, List.of("A"), List.of(List.of("new")), false));
        assertEquals("A file with that name appeared in the meantime, so nothing was replaced. "
                + "Export again to choose what to do.", e.getMessage());
        assertEquals("someone else", Files.readString(file));
        try (Stream<Path> files = Files.list(dir)) {
            assertEquals(List.of(file), files.toList());
        }
        assertEquals(1, CsvFile.write(dir.resolve("fresh.csv"), List.of("A"), List.of(List.of("new")), false));
        assertEquals("A\r\nnew\r\n", text(dir.resolve("fresh.csv")));
    }

    @Test
    void rowBuilders() {
        Book book = new Book(1, "9780000000011", "=Title, one", "Siti", 1, "Fiction", 2001, new BigDecimal("12.5"), 4);
        CsvExport.Table books = CsvExport.books(List.of(book));
        assertEquals(List.of("9780000000011", "\"'=Title, one\"", "Siti",
                "Fiction", "2001", "12.50", "4"), books.rows().get(0));
        assertEquals(7, books.header().size());

        CsvExport.Table customers = CsvExport.customers(List.of(new Customer(7, "Test Customer", "+60 123456789", "")));
        assertEquals(List.of("7", "Test Customer", "+60 123456789", ""), customers.rows().get(0));

        OffsetDateTime time = LocalDate.of(2026, 3, 9).atTime(9, 0).atZone(ZoneId.systemDefault()).toOffsetDateTime();
        SaleLine line = new SaleLine(3, time, 7, "Test Customer", "9780000000011", "Book", 3, new BigDecimal("10.50"),
                true, "tester");
        CsvExport.Table sales = CsvExport.sales(List.of(line));
        assertEquals(sales.header().size(), sales.rows().get(0).size());
        assertEquals(List.of("3", "2026-03-09 09:00", "7", "Test Customer", "9780000000011", "Book", "3", "10.50",
                "31.50", "Voided", "tester"), sales.rows().get(0));
    }
}
