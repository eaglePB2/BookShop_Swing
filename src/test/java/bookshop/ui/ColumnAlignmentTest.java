package bookshop.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import bookshop.db.ReportStore;
import bookshop.db.TestDatabase;
import bookshop.model.CustomerInput;
import bookshop.model.SaleLineInput;
import java.awt.Component;
import java.awt.Insets;
import java.awt.Rectangle;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * In all five tables a cell's text starts (words, IDs, years) or ends (amounts, counts) where its header's does.
 * Positions come from laying out the label each renderer returns, in the column it is painted in.
 */
class ColumnAlignmentTest {

    private static final String WINDOWS = "com.sun.java.swing.plaf.windows.WindowsLookAndFeel";
    private static final Set<String> RIGHT = Set.of("Price (RM)", "Amount (RM)", "Stock", "Qty", "Line total (RM)");

    private String previous;
    private SalesFixture f;

    @BeforeEach
    void setUp() throws Exception {
        previous = UIManager.getLookAndFeel().getClass().getName();
        f = new SalesFixture();
        // Customer and sale IDs 9 and 10: as text they would sort the wrong way round.
        TestDatabase.execute(f.database, "ALTER TABLE customer ALTER COLUMN id RESTART WITH 9");
        TestDatabase.execute(f.database, "ALTER TABLE sale ALTER COLUMN id RESTART WITH 9");
        f.customers.add(new CustomerInput("Nine Test", "+60 1234560", ""));
        f.customers.add(new CustomerInput("Ten Test", "+60 1234561", ""));
        for (int customer : new int[] {9, 10}) {
            f.sales.save(customer, f.staff.id(), List.of(new SaleLineInput(f.bookA, 1, new BigDecimal("10.50"))));
        }
    }

    @AfterEach
    void restore() throws Exception {
        UIManager.setLookAndFeel(previous);
    }

    /** The five tables, filled, at the size of the default window. Each entry's panel is idle. */
    private Map<String, JTable> tables(String lookAndFeel) throws Exception {
        UIManager.setLookAndFeel(lookAndFeel);
        SalesPanel sales = f.panel(new FakePrompts());
        JComponent[] panels = Swing.onEdt(() -> new JComponent[] {sales, new CustomersPanel(f.customers),
            new BooksPanel(f.books), new ReportsPanel(new ReportStore(f.database), f.books, f.customers)});
        for (JComponent panel : panels) {
            Swing.onEdt(((Reloadable) panel)::reload);
            Swing.settle(panel);
        }
        Swing.type(sales, "bookFilter", "Book A");
        Swing.click(sales, "addLine");
        Map<String, JTable> tables = new LinkedHashMap<>();
        tables.put("sales", table(panels[0], "table"));
        tables.put("lines", table(panels[0], "lines"));
        tables.put("customers", table(panels[1], "table"));
        tables.put("books", table(panels[2], "table"));
        tables.put("low stock", table(panels[3], "table"));
        Swing.onEdt(() -> tables.values().forEach(t -> {
            t.setSize(960, 200);
            t.doLayout();
        }));
        return tables;
    }

    private static JTable table(JComponent panel, String name) {
        return Swing.onEdt(() -> Swing.find(panel, name, JTable.class));
    }

    /** Where the label's text is painted, left and right edge, when the label fills {@code at}. */
    private static int[] textEdges(Component component, Rectangle at) {
        JLabel label = (JLabel) component;
        Insets in = label.getInsets();
        Rectangle view = new Rectangle(in.left, in.top, at.width - in.left - in.right, at.height - in.top - in.bottom);
        Rectangle icon = new Rectangle();
        Rectangle text = new Rectangle();
        SwingUtilities.layoutCompoundLabel(label, label.getFontMetrics(label.getFont()), label.getText(),
                label.getIcon(), label.getVerticalAlignment(), label.getHorizontalAlignment(),
                label.getVerticalTextPosition(), label.getHorizontalTextPosition(), view, icon, text,
                label.getIconTextGap());
        return new int[] {at.x + text.x, at.x + text.x + text.width};
    }

    private static int[] headerText(JTable table, int column) {
        Component header = table.getTableHeader().getDefaultRenderer().getTableCellRendererComponent(table,
                table.getColumnName(column), false, false, -1, column);
        return textEdges(header, table.getTableHeader().getHeaderRect(column));
    }

    private static int[] cellText(JTable table, int row, int column, boolean selected, boolean focus) {
        Component cell = table.getCellRenderer(row, column).getTableCellRendererComponent(table,
                table.getValueAt(row, column), selected, focus, row, column);
        return textEdges(cell, table.getCellRect(row, column, false));
    }

    /** The columns whose cell text is not where the header text is, in any selection and focus state. */
    private static List<String> misaligned(Map<String, JTable> tables) {
        List<String> wrong = new ArrayList<>();
        tables.forEach((name, table) -> {
            for (int column = 0; column < table.getColumnCount(); column++) {
                check(table, name, column, wrong);
            }
        });
        return wrong;
    }

    private static void check(JTable table, String name, int column, List<String> wrong) {
        int edge = RIGHT.contains(table.getColumnName(column)) ? 1 : 0;
        int header = headerText(table, column)[edge];
        for (int state = 0; state < 4; state++) {
            int cell = cellText(table, 0, column, state % 2 == 1, state >= 2)[edge];
            if (cell != header) {
                wrong.add(name + "/" + table.getColumnName(column) + " state " + state + ": " + cell + " not " + header);
            }
        }
    }

    /** A short text of a right column ends near the column's right edge, of a left column starts near its left. */
    private static void assertSides(Map<String, JTable> tables) {
        tables.forEach((name, table) -> {
            for (int column = 0; column < table.getColumnCount(); column++) {
                Rectangle at = table.getTableHeader().getHeaderRect(column);
                int[] text = headerText(table, column);
                boolean right = RIGHT.contains(table.getColumnName(column));
                int gap = right ? at.x + at.width - text[1] : text[0] - at.x;
                assertEquals(true, gap >= 0 && gap <= 6, name + "/" + table.getColumnName(column) + " gap " + gap);
            }
        });
    }

    private void assertAligned(String lookAndFeel) throws Exception {
        Map<String, JTable> tables = tables(lookAndFeel);
        Swing.onEdt(() -> {
            assertEquals(List.of(), misaligned(tables), "unsorted");
            assertSides(tables);
            // Sorted by every right-aligned column in turn: the arrow must not move either text.
            tables.values().forEach(ColumnAlignmentTest::assertAlignedWhenSorted);
        });
    }

    private static void assertAlignedWhenSorted(JTable table) {
        for (int column = 0; column < table.getColumnCount(); column++) {
            if (table.getRowSorter() != null && RIGHT.contains(table.getColumnName(column))) {
                table.getRowSorter().toggleSortOrder(column);
                List<String> wrong = new ArrayList<>();
                check(table, "sorted", column, wrong);
                assertEquals(List.of(), wrong);
                assertSides(Map.of("sorted", table));
            }
        }
    }

    @Test
    void cellsLineUpWithHeadersInTheWindowsLook() throws Exception {
        assertAligned(WINDOWS);
    }

    /** This look draws the sort arrow beside the header text, where the Windows one draws it above. */
    @Test
    void cellsLineUpWithHeadersWhereTheSortArrowSitsBesideTheText() throws Exception {
        assertAligned(UIManager.getCrossPlatformLookAndFeelClassName());
    }

    @Test
    void theQtyEditorKeepsTheNumberWhereItWas() throws Exception {
        for (String lookAndFeel : List.of(WINDOWS, UIManager.getCrossPlatformLookAndFeelClassName())) {
            JTable lines = tables(lookAndFeel).get("lines");
            Swing.onEdt(() -> {
                int shown = cellText(lines, 0, NewSaleLines.QTY, true, true)[1];
                // Twice: the second edit must not add the padding again.
                for (int edit = 0; edit < 2; edit++) {
                    assertEquals(shown, editorTextEnd(lines), lookAndFeel + " edit " + edit);
                    lines.getCellEditor().cancelCellEditing();
                }
            });
        }
    }

    private static int editorTextEnd(JTable lines) {
        lines.editCellAt(0, NewSaleLines.QTY);
        JTextField editor = (JTextField) lines.getEditorComponent();
        try {
            return editor.getX() + (int) editor.modelToView2D(editor.getText().length()).getX();
        } catch (javax.swing.text.BadLocationException e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void idsAndYearsStillSortAsNumbers() throws Exception {
        Map<String, JTable> tables = tables(WINDOWS);
        Swing.onEdt(() -> {
            assertEquals(List.of(9, 10), sorted(tables.get("sales"), 0));
            assertEquals(List.of(9, 10), sorted(tables.get("sales"), 1));
            assertEquals(List.of(1, 2, 9, 10), sorted(tables.get("customers"), 0));
            assertEquals(Integer.class, tables.get("books").getColumnClass(4));
        });
    }

    private static List<Object> sorted(JTable table, int column) {
        table.getRowSorter().setSortKeys(null);
        table.getRowSorter().toggleSortOrder(column);
        List<Object> values = new ArrayList<>();
        for (int row = 0; row < table.getRowCount(); row++) {
            values.add(table.getValueAt(row, column));
        }
        return values;
    }
}
