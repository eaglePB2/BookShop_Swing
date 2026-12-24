package bookshop.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import bookshop.model.SaleSearch;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import javax.swing.JTable;
import javax.swing.JTextField;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Sales loads that overlap: a load waits on a latch keyed by its search text, so the order is exact. */
class OverlappingSalesTest {

    private static final class GatedSales extends SalesPanel {
        private final Map<String, CountDownLatch> open = new ConcurrentHashMap<>();
        private final Map<String, CountDownLatch> started = new ConcurrentHashMap<>();
        private final Semaphore finished = new Semaphore(0);

        GatedSales(SalesFixture f) {
            super(f.sales, f.customers, f.books, f.staff);
        }

        void hold(String text) {
            started.put(text, new CountDownLatch(1));
            open.put(text, new CountDownLatch(1));
        }

        void release(String text) {
            open.get(text).countDown();
        }

        void awaitStarted(String text) throws InterruptedException {
            assertTrue(started.computeIfAbsent(text, t -> new CountDownLatch(1)).await(5, TimeUnit.SECONDS));
        }

        void awaitFinished() throws InterruptedException {
            assertTrue(finished.tryAcquire(5, TimeUnit.SECONDS));
        }

        @Override
        Snapshot snapshot(SaleSearch find) throws SQLException {
            started.computeIfAbsent(find.text(), t -> new CountDownLatch(1)).countDown();
            CountDownLatch gate = open.get(find.text());
            try {
                if (gate != null) {
                    gate.await();
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return super.snapshot(find);
        }

        @Override
        void workFinished() {
            finished.release();
        }
    }

    private SalesFixture fixture;
    private GatedSales panel;

    @BeforeEach
    void setUp() throws Exception {
        fixture = new SalesFixture();
        int aiman = fixture.customers.search("Aiman").get(0).id();
        int siti = fixture.customers.search("Siti").get(0).id();
        fixture.sales.save(aiman, fixture.staff.id(), List.of(new bookshop.model.SaleLineInput(
                fixture.bookA, 1, new java.math.BigDecimal("10.50"))));
        fixture.sales.save(siti, fixture.staff.id(), List.of(new bookshop.model.SaleLineInput(
                fixture.bookB, 1, new java.math.BigDecimal("3.00"))));
        panel = Swing.onEdt(() -> new GatedSales(fixture));
        panel.prompts = new FakePrompts();
    }

    private static void enter(GatedSales panel, String text) {
        Swing.onEdt(() -> {
            JTextField field = Swing.find(panel, "search", JTextField.class);
            field.setText(text);
            field.postActionEvent();
        });
    }

    @Test
    void anOlderAnswerArrivingAfterANewerOneIsNotShown() throws InterruptedException {
        panel.hold("aiman");
        enter(panel, "aiman");
        panel.awaitStarted("aiman");
        enter(panel, "siti");
        panel.awaitStarted("siti");
        panel.awaitFinished();
        assertEquals("Siti Example", Swing.cell(panel, 0, 2));

        panel.release("aiman");
        panel.awaitFinished();
        assertEquals(1, Swing.rows(panel));
        assertEquals("Siti Example", Swing.cell(panel, 0, 2));
        assertTrue(Swing.enabled(panel, "find"));
    }

    @Test
    void theNewSaleStaysSelectedWhenANewerLoadReplacesTheLoadThatWasToSelectIt() throws Exception {
        Swing.onEdt(panel::reload);
        panel.awaitFinished();
        Swing.type(panel, "customerFilter", "Aiman");
        Swing.type(panel, "bookFilter", "9780000000011");
        Swing.click(panel, "addLine");
        // Saving reloads with the search cleared; that load is held while a newer search is made.
        panel.hold("");
        Swing.onEdt(() -> Swing.find(panel, "saveSale", javax.swing.AbstractButton.class).doClick());
        panel.awaitFinished();
        panel.awaitStarted("");

        enter(panel, "aiman");
        panel.awaitStarted("aiman");
        panel.awaitFinished();
        assertEquals(3, Swing.cell(panel, 0, 0));
        assertEquals(0, Swing.onEdt(() -> Swing.find(panel, "table", JTable.class).getSelectedRow()));

        panel.release("");
        panel.awaitFinished();
        assertEquals(0, Swing.onEdt(() -> Swing.find(panel, "table", JTable.class).getSelectedRow()));
        assertEquals(2, Swing.rows(panel));
    }
}
