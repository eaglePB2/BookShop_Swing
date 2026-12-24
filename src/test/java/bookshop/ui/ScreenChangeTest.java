package bookshop.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;

/** No window is shown: the text gets wider and the change of screen is announced the way Java announces it. */
class ScreenChangeTest {

    private static final int OLD_WIDTH = 60;
    private static final int NEW_WIDTH = 90;

    private int textWidth = OLD_WIDTH;

    /** A button deep inside a laid-out panel, as wide as its text. */
    private final class Screen extends JPanel {
        final JButton button = new JButton();

        Screen() {
            super(new BorderLayout());
            button.setUI(new javax.swing.plaf.basic.BasicButtonUI() {
                @Override
                public Dimension getPreferredSize(javax.swing.JComponent c) {
                    return new Dimension(textWidth, 20);
                }
            });
            JPanel row = new JPanel(new FlowLayout());
            row.add(button);
            add(row);
            setSize(400, 200);
            addNotify();
            validate();
        }

        void moveToAnotherScreen() {
            firePropertyChange("graphicsConfiguration", "old", "new");
        }
    }

    @Test
    void buttonsAreMeasuredAgainOnAnotherScreen() throws Exception {
        Screen[] screens = new Screen[2];
        SwingUtilities.invokeAndWait(() -> {
            screens[0] = new Screen();
            screens[1] = new Screen();
            ScreenChange.relayout(screens[0]);
            assertEquals(OLD_WIDTH, screens[0].button.getWidth());
            textWidth = NEW_WIDTH;
            for (Screen screen : screens) {
                screen.moveToAnotherScreen();
                screen.validate();
            }
        });
        SwingUtilities.invokeAndWait(() -> {
            assertEquals(NEW_WIDTH, screens[0].button.getWidth());
            assertEquals(OLD_WIDTH, screens[1].button.getWidth(), "without the fix the button keeps its old width");
        });
    }
}
