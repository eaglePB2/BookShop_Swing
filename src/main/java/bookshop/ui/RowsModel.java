package bookshop.ui;

import java.util.List;
import javax.swing.table.AbstractTableModel;

/** Read-only table data. Typed columns make numbers sort as numbers. */
final class RowsModel extends AbstractTableModel {

    private final String[] headers;
    private final Class<?>[] types;
    private List<Object[]> rows = List.of();

    RowsModel(String[] headers, Class<?>[] types) {
        this.headers = headers;
        this.types = types;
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
