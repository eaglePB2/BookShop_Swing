package bookshop.ui;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import bookshop.db.Days;
import bookshop.db.ReportStore;
import bookshop.export.CsvWriteException;
import bookshop.model.SaleLineInput;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import bookshop.export.HeldFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import javax.swing.JLabel;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ReportsPanelTest {

    /** Lets a test hold one load (by its limit text) and learn when work ends. */
    private static final class Gated extends ReportsPanel {
        private final CountDownLatch gate = new CountDownLatch(1);
        private final CountDownLatch started = new CountDownLatch(1);
        private final Semaphore finished = new Semaphore(0);
        private volatile int holdLimit = -1;
        private final java.util.concurrent.atomic.AtomicInteger reloads = new java.util.concurrent.atomic.AtomicInteger();

        Gated(SalesFixture f) {
            super(new ReportStore(f.database), f.books, f.customers);
        }

        @Override
        public void reload() {
            reloads.incrementAndGet();
            super.reload();
        }

        @Override
        Snapshot snapshot(Query query) throws java.sql.SQLException {
            if (query.limit() == holdLimit) {
                started.countDown();
                try {
                    gate.await();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
            return super.snapshot(query);
        }

        @Override
        void workFinished() {
            finished.release();
        }
    }

    @TempDir
    Path dir;
    private SalesFixture f;
    private ReportsPanel panel;
    private final FakePrompts prompts = new FakePrompts();
    private PageMessages page;
    private final List<String> suggestions = new ArrayList<>();
    private Optional<Path> chosen = Optional.empty();

    @BeforeEach
    void setUp() throws Exception {
        f = new SalesFixture();
        panel = Swing.onEdt(() -> new ReportsPanel(new ReportStore(f.database), f.books, f.customers));
        use(panel);
    }

    private void use(ReportsPanel p) {
        p.prompts = prompts;
        page = PageMessages.watch(p);
        p.files = (parent, name) -> {
            suggestions.add(name);
            return chosen;
        };
    }

    private void sell(int book, int quantity, String price) throws Exception {
        f.sales.save(1, f.staff.id(), List.of(new SaleLineInput(book, quantity, new BigDecimal(price))));
    }

    private void load() {
        Swing.onEdt(panel::reload);
        Swing.settle(panel);
    }

    private String label(String name) {
        return Swing.onEdt(() -> Swing.find(panel, name, JLabel.class).getText());
    }

    private static String today() {
        return java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy").format(LocalDate.now());
    }

    @Test
    void startsOnThisMonthWithTheFiguresAndTheLowStockList() throws Exception {
        sell(f.bookA, 2, "10.50");
        sell(f.bookB, 1, "3.00");
        f.sales.voidSale(f.sales.save(1, f.staff.id(), List.of(new SaleLineInput(f.bookA, 1, new BigDecimal("10.50")))));
        load();
        assertEquals(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy").format(LocalDate.now().withDayOfMonth(1)),
                Swing.text(panel, "from"));
        assertEquals(today(), Swing.text(panel, "to"));
        assertEquals("5", Swing.text(panel, "limit"));
        assertEquals("Sales: 2", label("salesCount"));
        assertEquals("Books sold: 3", label("booksSold"));
        assertEquals("Total: RM 24.00", label("amount"));
        assertEquals(2, Swing.rows(panel));
        assertEquals(3, Swing.cell(panel, 0, 4));
        assertEquals(" ", label("empty"));
        assertTrue(Swing.onEdt(() -> Swing.find(panel, "find", javax.swing.JButton.class).isEnabled()));
    }

    @Test
    void showsWhenNoBookIsLow() {
        Swing.type(panel, "limit", "2");
        Swing.onEdt(() -> Swing.find(panel, "limit", JTextField.class).postActionEvent());
        Swing.settle(panel);
        assertEquals(0, Swing.rows(panel));
        assertEquals("No books at or below 2.", label("empty"));
    }

    @Test
    void badTextIsExplainedKeptAndTheOldFiguresStay() throws Exception {
        sell(f.bookA, 2, "10.50");
        load();
        String[][] cases = {{"from", "31/02/2026", "From date"}, {"to", "tomorrow", "To date"},
            {"limit", "-1", "limit"}};
        for (String[] c : cases) {
            Swing.type(panel, c[0], c[1]);
            Swing.click(panel, "find");
            assertEquals(c[1], Swing.text(panel, c[0]));
            assertTrue(page.log.get(page.log.size() - 1).contains(c[2]), c[0]);
            assertTrue(page.marked(c[0]), c[0]);
            assertEquals(1, page.markedCount(), c[0]);
            Swing.type(panel, c[0], c[0].equals("limit") ? "5" : today());
            assertEquals("", page.current(), c[0]);
        }
        assertEquals(3, page.log.size());
        Swing.type(panel, "from", "02/01/2099");
        Swing.click(panel, "find");
        assertEquals(4, page.log.size());
        assertTrue(page.log.get(3).contains("From date must not be after"));
        assertTrue(page.marked("from"));
        assertTrue(prompts.problems.isEmpty());
        assertEquals("02/01/2099", Swing.text(panel, "from"));
        assertEquals("Sales: 1", label("salesCount"));
        assertEquals(2, Swing.rows(panel));
    }

    // ---- quick date buttons

    private void clickOn(LocalDate day, String button) {
        Swing.onEdt(() -> panel.today = () -> day);
        Swing.click(panel, button);
    }

    private void assertDays(String from, String to) {
        assertEquals(from, Swing.text(panel, "from"));
        assertEquals(to, Swing.text(panel, "to"));
    }

    @Test
    void todayThisMonthAndLastMonthFillTheDaysAndLoadAtOnce() throws Exception {
        sell(f.bookA, 2, "10.50");
        LocalDate now = LocalDate.now();
        clickOn(LocalDate.of(2020, 5, 17), "today");
        assertDays("17/05/2020", "17/05/2020");
        assertEquals("Sales: 0", label("salesCount"));
        clickOn(now, "today");
        assertDays(Days.format(now), Days.format(now));
        assertEquals("Sales: 1", label("salesCount"));
        assertEquals("Total: RM 21.00", label("amount"));
        clickOn(LocalDate.of(2020, 5, 17), "thisMonth");
        assertDays("01/05/2020", "17/05/2020");
        clickOn(now, "thisMonth");
        assertEquals("Sales: 1", label("salesCount"));
        clickOn(now, "lastMonth");
        assertEquals("Sales: 0", label("salesCount"));
        assertEquals(List.of(), prompts.problems);
        assertEquals(List.of(), page.log);
    }

    @Test
    void lastMonthHandlesTheFirstJanuaryAndLeapYears() {
        Object[][] cases = {
            {LocalDate.of(2026, 1, 1), "01/12/2025", "31/12/2025"},
            {LocalDate.of(2026, 3, 1), "01/02/2026", "28/02/2026"},
            {LocalDate.of(2028, 3, 15), "01/02/2028", "29/02/2028"},
            {LocalDate.of(2028, 3, 31), "01/02/2028", "29/02/2028"},
            {LocalDate.of(2026, 12, 25), "01/11/2026", "30/11/2026"}};
        for (Object[] c : cases) {
            clickOn((LocalDate) c[0], "lastMonth");
            assertDays((String) c[1], (String) c[2]);
        }
    }

    @Test
    void thisMonthOnTheFirstAndOnALeapMarchFirst() {
        clickOn(LocalDate.of(2028, 3, 1), "thisMonth");
        assertDays("01/03/2028", "01/03/2028");
        clickOn(LocalDate.of(2028, 2, 29), "thisMonth");
        assertDays("01/02/2028", "29/02/2028");
    }

    @Test
    void theDayIsReadAtEachClickNotWhenTheTabWasBuilt() {
        clickOn(LocalDate.of(2030, 1, 31), "today");
        assertDays("31/01/2030", "31/01/2030");
        clickOn(LocalDate.of(2030, 2, 1), "today");
        assertDays("01/02/2030", "01/02/2030");
        clickOn(LocalDate.of(2030, 2, 1), "lastMonth");
        assertDays("01/01/2030", "31/01/2030");
    }

    @Test
    void aBadLimitIsExplainedTheNewDaysStayAndTheOldFiguresStay() throws Exception {
        sell(f.bookA, 2, "10.50");
        load();
        Swing.type(panel, "limit", "-1");
        clickOn(LocalDate.of(2020, 5, 17), "today");
        assertEquals(1, page.log.size());
        assertTrue(page.log.get(0).contains("limit"));
        assertTrue(page.marked("limit"));
        assertTrue(prompts.problems.isEmpty());
        assertDays("17/05/2020", "17/05/2020");
        assertEquals("-1", Swing.text(panel, "limit"));
        assertEquals("Sales: 1", label("salesCount"));
    }

    @Test
    void theQuickButtonsAreDisabledWhileBusyAndDoNothingIfClicked() throws Exception {
        Gated gated = Swing.onEdt(() -> new Gated(f));
        use(gated);
        gated.holdLimit = 5;
        Swing.onEdt(gated::reload);
        assertTrue(gated.started.await(5, TimeUnit.SECONDS));
        String before = Swing.text(gated, "from");
        for (String name : List.of("today", "thisMonth", "lastMonth")) {
            assertFalse(Swing.enabled(gated, name), name);
            Swing.onEdt(() -> {
                gated.today = () -> LocalDate.of(2020, 5, 17);
                for (var l : Swing.find(gated, name, javax.swing.JButton.class).getActionListeners()) {
                    l.actionPerformed(null);
                }
            });
            assertEquals(before, Swing.text(gated, "from"), name);
        }
        assertEquals(1, gated.reloads.get());
        gated.gate.countDown();
        assertTrue(gated.finished.tryAcquire(5, TimeUnit.SECONDS));
        Swing.settle(gated);
        assertTrue(Swing.enabled(gated, "today") && Swing.enabled(gated, "thisMonth") && Swing.enabled(gated, "lastMonth"));
    }

    @Test
    void shortTypedDaysWorkAndTheOthersAreExplainedOnReports() throws Exception {
        sell(f.bookA, 1, "10.50");
        LocalDate now = LocalDate.now();
        Swing.type(panel, "from", "1/1/" + now.getYear());
        Swing.type(panel, "to", Days.format(now));
        Swing.click(panel, "find");
        assertEquals(List.of(), prompts.problems);
        assertEquals(List.of(), page.log);
        assertEquals("Sales: 1", label("salesCount"));
        String[][] bad = {{"from", "1/12/26", "From date"}, {"to", "001/12/2026", "To date"},
            {"to", "31/2/2026", "To date"}};
        for (String[] c : bad) {
            Swing.type(panel, c[0], c[1]);
            Swing.click(panel, "find");
            assertTrue(page.log.get(page.log.size() - 1).contains(c[2]), c[1]);
            assertTrue(page.marked(c[0]), c[1]);
            assertTrue(prompts.problems.isEmpty());
            assertEquals(c[1], Swing.text(panel, c[0]));
            Swing.type(panel, c[0], Days.format(now));
        }
        assertEquals("Sales: 1", label("salesCount"));
    }

    @Test
    void enterInADateFieldShows() throws Exception {
        sell(f.bookA, 1, "10.50");
        Swing.onEdt(() -> Swing.find(panel, "to", JTextField.class).postActionEvent());
        Swing.settle(panel);
        assertEquals("Sales: 1", label("salesCount"));
    }

    @Test
    void reloadShowsNewSalesAndReadsTheCurrentTextWithoutComplaining() throws Exception {
        load();
        assertEquals("Sales: 0", label("salesCount"));
        sell(f.bookA, 1, "10.50");
        load();
        assertEquals("Sales: 1", label("salesCount"));
        Swing.type(panel, "from", "nonsense");
        load();
        assertEquals("Sales: 1", label("salesCount"));
        assertTrue(prompts.problems.isEmpty());
        assertTrue(page.log.isEmpty());
    }

    @Test
    void selectingTheReportsTabReloads() throws Exception {
        sell(f.bookA, 1, "10.50");
        JTabbedPane tabs = Swing.onEdt(() -> new MainTabs(new javax.swing.JPanel(), new CustomersPanel(f.customers),
                new BooksPanel(f.books), panel));
        Swing.onEdt(() -> tabs.setSelectedIndex(3));
        Swing.settle(panel);
        assertEquals("Sales: 1", label("salesCount"));
    }

    @Test
    void anOlderAnswerArrivingLateIsNotShownAndButtonsFollowTheWork() throws Exception {
        Gated gated = Swing.onEdt(() -> new Gated(f));
        use(gated);
        panel = gated;
        gated.holdLimit = 5;
        Swing.onEdt(gated::reload);
        assertTrue(gated.started.await(5, TimeUnit.SECONDS));
        assertFalse(Swing.enabled(gated, "find"));
        assertFalse(Swing.enabled(gated, "exportBooks"));
        assertTrue(Swing.onEdt(() -> Swing.find(gated, "limit", JTextField.class).isEnabled()));
        Swing.type(gated, "limit", "9");
        Swing.onEdt(gated::reload);
        assertTrue(gated.finished.tryAcquire(5, TimeUnit.SECONDS));
        assertEquals(2, Swing.rows(gated));
        gated.gate.countDown();
        assertTrue(gated.finished.tryAcquire(5, TimeUnit.SECONDS));
        Swing.settle(gated);
        assertEquals(2, Swing.rows(gated));
        sell(f.bookA, 1, "10.50");
        Swing.type(gated, "limit", "4");
        load();
        assertEquals(1, Swing.rows(gated));
        assertTrue(Swing.enabled(gated, "exportSales"));
    }

    // ---- export

    private byte[] bytes(Path file) throws Exception {
        return Files.readAllBytes(file);
    }

    @Test
    void exportBooksWritesTheFileAndSaysWhereAndHowMany() throws Exception {
        Path target = dir.resolve("out.csv");
        chosen = Optional.of(target);
        Swing.click(panel, "exportBooks");
        assertEquals(List.of("books-" + LocalDate.now() + ".csv"), suggestions);
        byte[] data = bytes(target);
        assertArrayEquals(new byte[] {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF},
                java.util.Arrays.copyOf(data, 3));
        assertTrue(new String(data, StandardCharsets.UTF_8).contains("9780000000011"));
        assertEquals(List.of("Saved 2 rows to " + target.toAbsolutePath() + "."), prompts.infos);
        assertTrue(prompts.errors.isEmpty());
    }

    @Test
    void exportCustomersAndSalesSuggestTheirNames() throws Exception {
        sell(f.bookA, 1, "10.50");
        chosen = Optional.of(dir.resolve("c"));
        Swing.click(panel, "exportCustomers");
        Swing.type(panel, "from", "01/01/2026");
        Swing.type(panel, "to", "31/01/2026");
        Swing.click(panel, "exportSales");
        assertEquals(List.of("customers-" + LocalDate.now() + ".csv"), suggestions.subList(0, 1));
        assertEquals("There are no sales in that date range to export.", prompts.infos.get(1));
        assertTrue(Files.exists(dir.resolve("c.csv")));
        assertFalse(Files.exists(dir.resolve("c")));
        Swing.type(panel, "from", "01/01/2026");
        Swing.type(panel, "to", today());
        Swing.click(panel, "exportSales");
        assertEquals("sales-2026-01-01-to-" + LocalDate.now() + ".csv", suggestions.get(1));
        assertTrue(prompts.infos.get(2).startsWith("Saved 1 row to "), prompts.infos.get(2));
    }

    @Test
    void salesExportWithABadDateExplainsAndAsksNothing() {
        Swing.type(panel, "to", "x");
        Swing.click(panel, "exportSales");
        assertEquals(1, page.log.size());
        assertTrue(page.marked("to"));
        assertTrue(prompts.problems.isEmpty());
        assertTrue(suggestions.isEmpty());
    }

    @Test
    void cancellingDoesNothing() throws Exception {
        Swing.click(panel, "exportBooks");
        assertEquals(1, suggestions.size());
        assertTrue(prompts.infos.isEmpty());
        assertTrue(prompts.errors.isEmpty());
    }

    @Test
    void refusingToReplaceLeavesTheOldFile() throws Exception {
        Path target = dir.resolve("old.csv");
        Files.writeString(target, "old");
        chosen = Optional.of(target);
        prompts.answer = false;
        Swing.click(panel, "exportBooks");
        assertEquals(List.of("old.csv already exists. Replace it?"), prompts.questions);
        assertEquals("old", Files.readString(target));
        assertTrue(prompts.infos.isEmpty());
        try (Stream<Path> files = Files.list(dir)) {
            assertEquals(1, files.count());
        }
    }

    @Test
    void agreeingToReplaceOverwrites() throws Exception {
        Path target = dir.resolve("old.csv");
        Files.writeString(target, "old");
        chosen = Optional.of(target);
        Swing.click(panel, "exportBooks");
        assertTrue(Files.size(target) > 10);
        assertEquals(1, prompts.infos.size());
    }

    @Test
    void nothingToExportSaysSoWithoutAskingForAFile() throws Exception {
        bookshop.db.TestDatabase.execute(f.database, "UPDATE book SET active = false");
        bookshop.db.TestDatabase.execute(f.database, "UPDATE customer SET active = false");
        chosen = Optional.of(dir.resolve("x.csv"));
        Swing.click(panel, "exportBooks");
        Swing.click(panel, "exportCustomers");
        assertEquals(List.of("There are no books to export.", "There are no customers to export."), prompts.infos);
        assertTrue(suggestions.isEmpty());
        try (Stream<Path> files = Files.list(dir)) {
            assertEquals(0, files.count());
        }
    }

    @Test
    void aFailedWriteIsReportedAndLeavesNoTempFile() throws Exception {
        Path folder = dir.resolve("taken.csv");
        Files.createDirectory(folder);
        Files.writeString(folder.resolve("inside"), "x");
        chosen = Optional.of(folder);
        Swing.click(panel, "exportBooks");
        assertEquals(1, prompts.errors.size());
        assertTrue(prompts.errors.get(0) instanceof CsvWriteException);
        assertEquals(prompts.errors.get(0).getMessage(), Errors.message(prompts.errors.get(0)));
        assertTrue(prompts.infos.isEmpty());
        try (Stream<Path> files = Files.list(dir)) {
            assertEquals(List.of("taken.csv"), files.map(p -> p.getFileName().toString()).toList());
        }
    }

    @Test
    void csvIsAddedToAChosenNameWithoutIt() throws Exception {
        chosen = Optional.of(dir.resolve("report"));
        Swing.click(panel, "exportBooks");
        assertTrue(Files.exists(dir.resolve("report.csv")));
        assertFalse(Files.exists(dir.resolve("report")));
        assertTrue(prompts.infos.get(0).endsWith("report.csv."));
    }

    @Test
    void enterWhileBusyStartsNothingAndTheBoxesStayEnabled() throws Exception {
        Gated gated = Swing.onEdt(() -> new Gated(f));
        use(gated);
        gated.holdLimit = 5;
        Swing.onEdt(gated::reload);
        assertTrue(gated.started.await(5, TimeUnit.SECONDS));
        for (String name : List.of("from", "to", "limit")) {
            Swing.onEdt(() -> Swing.find(gated, name, JTextField.class).postActionEvent());
            assertTrue(Swing.onEdt(() -> Swing.find(gated, name, JTextField.class).isEnabled()), name);
        }
        assertEquals(1, gated.reloads.get());
        Swing.type(gated, "to", "not a date");
        Swing.onEdt(() -> Swing.find(gated, "to", JTextField.class).postActionEvent());
        assertTrue(prompts.problems.isEmpty());
        assertTrue(page.log.isEmpty());
        assertFalse(Swing.enabled(gated, "find"));
        gated.gate.countDown();
        assertTrue(gated.finished.tryAcquire(5, TimeUnit.SECONDS));
        assertEquals(1, gated.reloads.get());
    }

    @Test
    void thePanelStaysBusyFromTheClickToTheMessage() throws Exception {
        Path target = dir.resolve("old.csv");
        Files.writeString(target, "old");
        List<Boolean> idleAt = new ArrayList<>();
        Runnable look = () -> idleAt.add(anyEnabled());
        prompts.onQuestion = look;
        panel.files = (parent, name) -> {
            look.run();
            return Optional.of(target);
        };
        Swing.click(panel, "exportBooks");
        assertEquals(List.of(false, false), idleAt);
        assertEquals(1, prompts.infos.size());
        assertTrue(Swing.onEdt(() -> anyEnabled()));
    }

    private boolean anyEnabled() {
        return Stream.of("find", "today", "thisMonth", "lastMonth", "exportBooks", "exportCustomers", "exportSales")
                .anyMatch(n -> CatalogPanel.byName(panel, n) instanceof javax.swing.AbstractButton b && b.isEnabled());
    }

    @Test
    void aNameWindowsCannotHoldIsExplainedAndTheNextExportWorks() throws Exception {
        panel.files = (parent, name) -> {
            throw new java.nio.file.InvalidPathException("a\"b", "Illegal char");
        };
        Swing.click(panel, "exportBooks");
        assertEquals(List.of("That file name is not allowed. Choose another name."), prompts.problems);
        assertTrue(prompts.errors.isEmpty());
        assertTrue(prompts.infos.isEmpty());
        try (Stream<Path> files = Files.list(dir)) {
            assertEquals(0, files.count());
        }
        assertTrue(Swing.enabled(panel, "exportBooks") && Swing.enabled(panel, "find"));
        chosen = Optional.of(dir.resolve("ok.csv"));
        use(panel);
        Swing.click(panel, "exportBooks");
        assertTrue(Files.exists(dir.resolve("ok.csv")));
        assertEquals(1, prompts.infos.size());
    }

    @Test
    void aLockedFileKeepsItsContentAndTheUserIsToldPlainly() throws Exception {
        Assumptions.assumeTrue(HeldFile.available(), "needs Windows with PowerShell");
        Path target = dir.resolve("locked.csv");
        byte[] old = "old content".getBytes(StandardCharsets.UTF_8);
        Files.write(target, old);
        chosen = Optional.of(target);
        try (HeldFile held = HeldFile.hold(target, dir.resolve("ready.marker"))) {
            Swing.click(panel, "exportBooks");
        }
        assertEquals(List.of("locked.csv already exists. Replace it?"), prompts.questions);
        assertArrayEquals(old, Files.readAllBytes(target));
        try (Stream<Path> files = Files.list(dir)) {
            assertEquals(List.of(), files.filter(p -> p.getFileName().toString().endsWith(".tmp")).toList());
        }
        assertEquals(1, prompts.errors.size());
        assertTrue(prompts.errors.get(0) instanceof CsvWriteException);
        assertTrue(prompts.errors.get(0).getMessage().startsWith("The file could not be replaced. It may be open in another"),
                prompts.errors.get(0).getMessage());
        assertTrue(prompts.infos.isEmpty());
        assertTrue(Swing.enabled(panel, "exportBooks") && Swing.enabled(panel, "find"));
    }
}
