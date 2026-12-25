package bookshop.ui;

import java.awt.Component;
import java.awt.Insets;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.border.Border;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableColumn;

/**
 * Lines every cell up with its header: numbers right, everything else left ({@link RowsModel#rightAligned}), with the
 * padding the header itself uses at that moment. The header and the cells stay the look and feel's own.
 */
final class ColumnAlignment {

    /** A right-aligned text field stops its text this far short of its right inset, keeping room for the caret. */
    private static final int CARET_ROOM = 2;

    private ColumnAlignment() {
    }

    static void install(JTable table) {
        TableCellRenderer header = table.getTableHeader().getDefaultRenderer();
        table.getTableHeader().setDefaultRenderer((t, value, selected, focus, row, column) -> {
            Component cell = header.getTableCellRendererComponent(t, value, selected, focus, row, column);
            JLabel label = (JLabel) cell;
            boolean right = right(t, column);
            label.setHorizontalAlignment(right ? JLabel.RIGHT : JLabel.LEFT);
            // A sort icon drawn beside the text goes on the side that leaves the text where it is.
            label.setHorizontalTextPosition(right ? JLabel.TRAILING : JLabel.LEADING);
            return cell;
        });
        for (int i = 0; i < table.getColumnCount(); i++) {
            TableColumn column = table.getColumnModel().getColumn(i);
            column.setCellRenderer(ColumnAlignment::cell);
        }
    }

    /** The table's usual renderer for the column's type, asked each time so a later replacement still counts. */
    private static Component cell(JTable table, Object value, boolean selected, boolean focus, int row, int column) {
        Component cell = table.getDefaultRenderer(table.getColumnClass(column))
                .getTableCellRendererComponent(table, value, selected, focus, row, column);
        JLabel label = (JLabel) cell;
        label.setHorizontalAlignment(right(table, column) ? JLabel.RIGHT : JLabel.LEFT);
        // The renderer put its own border back just above, so this never piles up.
        label.setBorder(padded(label.getBorder(), label, table, column));
        return cell;
    }

    private static boolean right(JTable table, int column) {
        return ((RowsModel) table.getModel()).rightAligned(table.convertColumnIndexToModel(column));
    }

    /** The editor of a right-aligned column: its text ends where the number it replaces ended. */
    static void alignEditor(JComponent editor, Border own, JTable table, int column) {
        Border padded = padded(own, editor, table, column);
        editor.setBorder(BorderFactory.createCompoundBorder(padded,
                BorderFactory.createEmptyBorder(0, 0, 0, -CARET_ROOM)));
    }

    /**
     * {@code own} with its left and right insets made to match the header's. A cell is narrower than its header by
     * the column margin, split between the two sides.
     */
    private static Border padded(Border own, JComponent cell, JTable table, int column) {
        JComponent header = (JComponent) table.getTableHeader().getDefaultRenderer()
                .getTableCellRendererComponent(table, table.getColumnName(column), false, false, -1, column);
        Insets wanted = header.getInsets();
        Insets has = own.getBorderInsets(cell);
        int margin = table.getColumnModel().getColumnMargin();
        int left = wanted.left - margin / 2 - has.left;
        int right = wanted.right - (margin - margin / 2) - has.right;
        return BorderFactory.createCompoundBorder(own, BorderFactory.createEmptyBorder(0, left, 0, right));
    }
}
