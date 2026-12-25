package bookshop.ui;

import java.util.Arrays;
import java.util.List;
import javax.swing.table.AbstractTableModel;

/** Read-only table data. Typed columns make numbers sort as numbers. */
class RowsModel extends AbstractTableModel {

    private final String[] headers;
    private final Class<?>[] types;
    private final int[] labels;
    private List<Object[]> rows = List.of();

    /** {@code labels} are the columns that hold a number used as a name (an ID, a year), not a quantity. */
    RowsModel(String[] headers, Class<?>[] types, int... labels) {
        this.headers = headers;
        this.types = types;
        this.labels = labels;
    }

    /** True for amounts and counts, which line up on the right. */
    boolean rightAligned(int column) {
        return Number.class.isAssignableFrom(types[column]) && Arrays.stream(labels).noneMatch(l -> l == column);
    }

    void setRows(List<Object[]> rows) {
        this.rows = rows;
        fireTableDataChanged();
    }

    @Override
    public int getRowCount() {
        return rows.size();
    }

    @Override
    public int getColumnCount() {
        return headers.length;
    }

    @Override
    public String getColumnName(int column) {
        return headers[column];
    }

    @Override
    public Class<?> getColumnClass(int column) {
        return types[column];
    }

    @Override
    public Object getValueAt(int row, int column) {
        return rows.get(row)[column];
    }
}
