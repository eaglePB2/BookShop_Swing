package bookshop.ui;

import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JViewport;
import javax.swing.UIManager;
import javax.swing.border.Border;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.JTextComponent;

/**
 * The one typing-mistake message a tab shows on the page: red text in a reserved spot and a red line on the box
 * at fault. Used by {@link WorkPanel} only. It goes away when the user changes that box or when {@link #clear} is
 * called; changes made inside {@link #quietly} (a load) do not count as the user's. Event thread only.
 */
final class FieldMessage {

    static final Color RED = new Color(0xA00000);

    /** The box that wears the red line (a table's scroll pane, else the box itself), and what it wore before. */
    private JComponent frame;
    private Border saved;
    /** The box the message is about; its accessible description is the message. */
    private JComponent field;
    private JTextArea spot;
    private final List<Runnable> unwatch = new ArrayList<>();
    private int quiet;

    /** A message place that always asks for the room of {@code lines} wrapped lines, so nothing moves when text appears. */
    static JTextArea spot(String name, int left, int lines) {
        JTextArea spot = new JTextArea() {
            @Override
            public Dimension getPreferredSize() {
                int room = lines * getFontMetrics(getFont()).getHeight();
                return new Dimension(0, room + getInsets().top + getInsets().bottom);
            }

            @Override
            public Dimension getMaximumSize() {
                return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
            }
        };
        spot.setName(name);
        spot.setEditable(false);
        spot.setFocusable(false);
        spot.setOpaque(false);
        spot.setLineWrap(true);
        spot.setWrapStyleWord(true);
        spot.setFont(UIManager.getFont("Label.font"));
        spot.setForeground(RED);
        spot.setBorder(BorderFactory.createEmptyBorder(0, left, 0, 0));
        return spot;
    }

    /** Replaces any earlier message; {@code box} may be null when the field has no component to mark. */
    void show(JComponent box, JTextArea where, String text) {
        clear();
        spot = where;
        spot.setText(text);
        if (box == null) {
            return;
        }
        field = box;
        frame = box.getParent() instanceof JViewport view && view.getParent() instanceof JScrollPane pane ? pane : box;
        saved = frame.getBorder();
        frame.setBorder(new RedBorder(saved));
        field.getAccessibleContext().setAccessibleDescription(text);
        if (box.getParent() instanceof PickerBox<?> picker) {
            listen(picker.filter);
            listen(picker.combo);
        } else {
            listen(box);
        }
    }

    void clear() {
        unwatch.forEach(Runnable::run);
        unwatch.clear();
        if (field != null) {
            field.getAccessibleContext().setAccessibleDescription(null);
            if (frame.getBorder() instanceof RedBorder) {
                frame.setBorder(saved);
            }
            field = null;
            frame = null;
            saved = null;
        }
        if (spot != null) {
            spot.setText("");
            spot = null;
        }
    }

    /** Clears the message only if it is written in this spot: an action about one part leaves the others' alone. */
    void clearIn(JTextArea where) {
        if (spot == where) {
            clear();
        }
    }

    void quietly(Runnable work) {
        quiet++;
        try {
            work.run();
        } finally {
            quiet--;
        }
    }

    /** Any change to a text box or choice by anyone but a load clears the message. */
    private void listen(JComponent box) {
        if (box instanceof JTextComponent text) {
            DocumentListener changed = new DocumentListener() {
                @Override
                public void insertUpdate(DocumentEvent e) {
                    changed();
                }

                @Override
                public void removeUpdate(DocumentEvent e) {
                    changed();
                }

                @Override
                public void changedUpdate(DocumentEvent e) {
                    changed();
                }
            };
            text.getDocument().addDocumentListener(changed);
            unwatch.add(() -> text.getDocument().removeDocumentListener(changed));
        } else if (box instanceof JComboBox<?> combo) {
            java.awt.event.ItemListener changed = e -> changed();
            combo.addItemListener(changed);
            unwatch.add(() -> combo.removeItemListener(changed));
        }
    }

    private void changed() {
        if (quiet == 0) {
            clear();
        }
    }

    /** Looks and sizes like the border it wraps, with a red line painted over its outer edge. */
    record RedBorder(Border inner) implements Border {

        @Override
        public void paintBorder(Component c, Graphics g, int x, int y, int width, int height) {
            if (inner != null) {
                inner.paintBorder(c, g, x, y, width, height);
            }
            g.setColor(RED);
            g.drawRect(x, y, width - 1, height - 1);
            g.drawRect(x + 1, y + 1, width - 3, height - 3);
        }

        @Override
        public Insets getBorderInsets(Component c) {
            return inner == null ? new Insets(0, 0, 0, 0) : inner.getBorderInsets(c);
        }

        @Override
        public boolean isBorderOpaque() {
            return inner != null && inner.isBorderOpaque();
        }
    }
}
