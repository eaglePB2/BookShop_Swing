package bookshop.ui;

import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JComponent;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JViewport;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/** What a panel shows on the page for typing mistakes: a log of every message shown, and which box is marked. */
final class PageMessages {

    /** Every message put on the page, in order, one entry per mistake. */
    final List<String> log = new ArrayList<>();
    private final Container panel;

    private PageMessages(Container panel) {
        this.panel = panel;
    }

    static PageMessages watch(Container panel) {
        PageMessages page = new PageMessages(panel);
        Swing.onEdt(() -> page.attach(panel));
        return page;
    }

    private void attach(Container root) {
        for (Component child : root.getComponents()) {
            if (child instanceof JTextArea area && isSpot(area)) {
                area.getDocument().addDocumentListener(new DocumentListener() {
                    @Override
                    public void insertUpdate(DocumentEvent e) {
                        log.add(area.getText());
                    }

                    @Override
                    public void removeUpdate(DocumentEvent e) {
                    }

                    @Override
                    public void changedUpdate(DocumentEvent e) {
                    }
                });
            }
            if (child instanceof Container inner) {
                attach(inner);
            }
        }
    }

    static boolean isSpot(Component c) {
        return c.getName() != null && c.getName().toLowerCase().endsWith("message");
    }

    /** The message showing now in all spots of the panel, or "". */
    String current() {
        return Swing.onEdt(() -> {
            StringBuilder text = new StringBuilder();
            collect(panel, text);
            return text.toString();
        });
    }

    private static void collect(Container root, StringBuilder text) {
        for (Component child : root.getComponents()) {
            if (child instanceof JTextArea area && isSpot(area)) {
                text.append(area.getText());
            }
            if (child instanceof Container inner) {
                collect(inner, text);
            }
        }
    }

    /** True when the box of this name (or the scroll pane around it) wears the red line. */
    boolean marked(String name) {
        return Swing.onEdt(() -> frame(Swing.find(panel, name, JComponent.class)).getBorder()
                instanceof FieldMessage.RedBorder);
    }

    static JComponent frame(JComponent box) {
        return box.getParent() instanceof JViewport view && view.getParent() instanceof JScrollPane pane ? pane : box;
    }

    /** How many boxes of the panel wear the red line. */
    int markedCount() {
        return Swing.onEdt(() -> count(panel));
    }

    private static int count(Container root) {
        int n = 0;
        for (Component child : root.getComponents()) {
            n += child instanceof JComponent c && c.getBorder() instanceof FieldMessage.RedBorder ? 1 : 0;
            n += child instanceof Container inner ? count(inner) : 0;
        }
        return n;
    }

    String description(String name) {
        return Swing.onEdt(() -> Swing.find(panel, name, JComponent.class).getAccessibleContext()
                .getAccessibleDescription());
    }
}
