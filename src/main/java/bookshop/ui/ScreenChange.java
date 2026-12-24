package bookshop.ui;

import java.awt.Component;
import java.awt.Container;
import javax.swing.SwingUtilities;

/**
 * Lays a window out again when it moves to a screen with another scale. Text is measured differently there, but
 * Swing keeps the sizes it worked out on the old screen until every component is invalidated, so labels are cut off.
 */
final class ScreenChange {

    private ScreenChange() {
    }

    static void relayout(Container root) {
        root.addPropertyChangeListener("graphicsConfiguration", e -> SwingUtilities.invokeLater(() -> {
            invalidateTree(root);
            root.validate();
            root.repaint();
        }));
    }

    private static void invalidateTree(Component component) {
        component.invalidate();
        if (component instanceof Container container) {
            for (Component child : container.getComponents()) {
                invalidateTree(child);
            }
        }
    }
}
