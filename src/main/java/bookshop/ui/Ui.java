package bookshop.ui;

import java.awt.Component;
import java.awt.FlowLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;

/** The small pieces every screen builds the same way. */
final class Ui {

    private Ui() {
    }

    static <C extends Component> C named(C component, String name) {
        component.setName(name);
        return component;
    }

    /** The text cut to {@code max} characters with an ellipsis, so a quoted user text cannot outgrow a message. */
    static String excerpt(String text, int max) {
        String stripped = text.strip();
        return stripped.length() <= max ? stripped : stripped.substring(0, max) + "\u2026";
    }

    static JButton button(String text, String name, char mnemonic) {
        JButton button = named(new JButton(text), name);
        button.setMnemonic(mnemonic);
        return button;
    }

    static JLabel label(String text, char mnemonic, Component target) {
        JLabel label = new JLabel(text);
        label.setDisplayedMnemonic(mnemonic);
        label.setLabelFor(target);
        return label;
    }

    static JPanel row(int align, Component... parts) {
        JPanel row = new JPanel(new FlowLayout(align, 6, 0));
        for (Component part : parts) {
            row.add(part);
        }
        return row;
    }

    static JPanel row(Component... parts) {
        return row(FlowLayout.LEFT, parts);
    }

    /** Name, filled viewport, row height, column widths and alignment: what every table here starts with. */
    static void table(JTable table, String name, int... widths) {
        table.setName(name);
        table.setFillsViewportHeight(true);
        table.setRowHeight(22);
        for (int i = 0; i < widths.length; i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }
        ColumnAlignment.install(table);
    }
}
