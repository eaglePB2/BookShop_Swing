package bookshop.ui;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import javax.swing.JPanel;

/**
 * A catalog panel whose load for a search text waits on a latch the test controls, so the order in which
 * loads start and finish is exact. It lists one row: the search text.
 */
final class GatedPanel extends CatalogPanel<String> {

    private final Map<String, CountDownLatch> open = new ConcurrentHashMap<>();
    private final Map<String, CountDownLatch> started = new ConcurrentHashMap<>();
    private final Semaphore finished = new Semaphore(0);

    GatedPanel() {
        super("Search:", new RowsModel(new String[] {"Text"}, new Class<?>[] {String.class}), 100);
        setForm(new JPanel());
    }

    /** From now on a load of this text blocks until {@link #release}. */
    void hold(String text) {
        open.put(text, new CountDownLatch(1));
    }

    void release(String text) {
        open.get(text).countDown();
    }

    /** Blocks until a load of this text is running in the background. */
    void awaitStarted(String text) throws InterruptedException {
        assertTrue(
                started.computeIfAbsent(text, t -> new CountDownLatch(1)).await(5, TimeUnit.SECONDS));
    }

    /** Blocks until one more piece of work has ended on the event thread. */
    void awaitFinished() throws InterruptedException {
        assertTrue(finished.tryAcquire(5, TimeUnit.SECONDS));
    }

    @Override
    List<String> rows(String text) throws InterruptedException {
        if (text.equals("boom")) {
            throw new IllegalStateException("boom");
        }
        started.computeIfAbsent(text, t -> new CountDownLatch(1)).countDown();
        CountDownLatch gate = open.get(text);
        if (gate != null) {
            gate.await();
        }
        return List.of(text);
    }

    @Override
    void workFinished() {
        finished.release();
    }

    @Override
    Object[] cells(String item) {
        return new Object[] {item};
    }

    @Override
    int idOf(String item) {
        return item.hashCode();
    }

    @Override
    void fill(String item) {
    }

    @Override
    void clearForm() {
    }

    @Override
    String addingText() {
        return "Adding";
    }

    @Override
    String editingText(String item) {
        return "Editing " + item;
    }

    @Override
    String removeText(String item) {
        return "Remove " + item;
    }

    @Override
    void deactivate(int id) {
    }

    @Override
    void save() {
    }
}
