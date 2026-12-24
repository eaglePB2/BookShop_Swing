package bookshop.ui;

import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;

/** Lays out labelled fields in a grid; each field takes two columns (label, field) plus any span. */
final class FormGrid {

    private final JPanel panel = new JPanel(new GridBagLayout());
    private int row;
    private boolean grows;

    /** {@code text} marks its mnemonic with a leading '&', e.g. "&Title". A scroll pane grows with the window. */
    void field(int column, String text, JComponent field, int span) {
        int mark = text.indexOf('&');
        JLabel label = new JLabel(text.replace("&", ""));
        label.setDisplayedMnemonic(text.charAt(mark + 1));
        label.setDisplayedMnemonicIndex(mark);
        boolean grows = field instanceof JScrollPane;
        this.grows |= grows;
        label.setLabelFor(grows ? ((JScrollPane) field).getViewport().getView()
                : field instanceof PhoneField phone ? phone.number : field);

        GridBagConstraints c = new GridBagConstraints();
        c.gridy = row;
        c.gridx = column;
        c.insets = new Insets(3, 6, 3, 6);
        c.anchor = grows ? GridBagConstraints.NORTHEAST : GridBagConstraints.EAST;
        panel.add(label, c);
        c.gridx = column + 1;
        c.gridwidth = span;
        c.weightx = 1;
        c.weighty = grows ? 1 : 0;
        c.fill = grows ? GridBagConstraints.BOTH : GridBagConstraints.HORIZONTAL;
        panel.add(field, c);
    }

    /** A line under a field, in the same columns as a field (no label); hidden components take no room. */
    void note(int column, JComponent note, int span) {
        GridBagConstraints c = new GridBagConstraints();
        c.gridy = row;
        c.gridx = column + 1;
        c.gridwidth = span;
        c.insets = new Insets(0, 6, 3, 6);
        c.anchor = GridBagConstraints.WEST;
        panel.add(note, c);
    }

    void nextRow() {
        row++;
    }

    /**
     * The finished form. Spare height goes to a field that grows; without one the rows stay together at the top
     * (a grid with no weight would centre them).
     */
    JPanel build() {
        if (!grows) {
            GridBagConstraints c = new GridBagConstraints();
            c.gridy = row + 1;
            c.weighty = 1;
            panel.add(new JPanel(), c);
        }
        return panel;
    }
}
