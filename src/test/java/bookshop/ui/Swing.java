package bookshop.ui;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.fail;

import java.awt.Component;
import java.awt.Container;
import java.util.concurrent.Callable;
import javax.swing.AbstractButton;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;

/** Drives panels from the test thread: everything touching a component runs on the event thread. */
final class Swing {

    static {
        System.setProperty("java.awt.headless", "true");
    }

    private Swing() {
    }

    static <T> T onEdt(Callable<T> work) {
        Object[] box = new Object[1];
        try {
            SwingUtilities.invokeAndWait(() -> {
                try {
                    box[0] = work.call();
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            });
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        @SuppressWarnings("unchecked")
        T result = (T) box[0];
        return result;
    }

    static void onEdt(Runnable work) {
        onEdt(() -> {
            work.run();
            return null;
        });
    }

    static <T extends Component> T find(Container root, String name, Class<T> type) {
        Component found = CatalogPanel.byName(root, name);
        assertNotNull(found, "no component named " + name);
        return type.cast(found);
    }

    /** Waits (at most 5 s) until the panel is idle again: its Find button is enabled. */
    static void settle(Container panel) {
        long end = System.nanoTime() + 5_000_000_000L;
        while (!onEdt(() -> find(panel, "find", AbstractButton.class).isEnabled())) {
            if (System.nanoTime() > end) {
                fail("The panel stayed busy for more than 5 seconds");
            }
            sleep();
        }
    }

    private static void sleep() {
        try {
            Thread.sleep(20);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    static void click(Container panel, String name) {
        onEdt(() -> find(panel, name, AbstractButton.class).doClick());
        settle(panel);
    }

    static void type(Container panel, String name, String text) {
        onEdt(() -> find(panel, name, JTextComponent.class).setText(text));
    }

    static String text(Container panel, String name) {
        return onEdt(() -> find(panel, name, JTextComponent.class).getText());
    }

    static void search(Container panel, String text) {
        onEdt(() -> {
            JTextField field = find(panel, "search", JTextField.class);
            field.setText(text);
            field.postActionEvent();
        });
        settle(panel);
    }

    static void selectRow(Container panel, int viewRow) {
        onEdt(() -> find(panel, "table", JTable.class).setRowSelectionInterval(viewRow, viewRow));
        settle(panel);
    }

    static Object cell(Container panel, int viewRow, int column) {
        return onEdt(() -> find(panel, "table", JTable.class).getValueAt(viewRow, column));
    }

    static int rows(Container panel) {
        return onEdt(() -> find(panel, "table", JTable.class).getRowCount());
    }

    /** A cell of another table of the panel, by its component name (for example "lines"). */
    static Object cell(Container panel, String table, int viewRow, int column) {
        return onEdt(() -> find(panel, table, JTable.class).getValueAt(viewRow, column));
    }

    static int rows(Container panel, String table) {
        return onEdt(() -> find(panel, table, JTable.class).getRowCount());
    }

    static boolean enabled(Container panel, String name) {
        return onEdt(() -> find(panel, name, AbstractButton.class).isEnabled());
    }

    static void sortBy(Container panel, int column, int times) {
        onEdt(() -> {
            JTable table = find(panel, "table", JTable.class);
            for (int i = 0; i < times; i++) {
                table.getRowSorter().toggleSortOrder(column);
            }
        });
    }

    /** Lays out every container top-down, as a window would on first show. */
    static void layoutAll(Container root) {
        root.doLayout();
        for (Component child : root.getComponents()) {
            if (child instanceof Container inner) {
                layoutAll(inner);
            }
        }
    }
}
