package bookshop.ui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;

/**
 * What the Books and Customers tabs share: search row, sortable table, mode heading, buttons and the
 * rule that nothing can be clicked while the database is busy. The subclass supplies the form and the data.
 */
abstract class CatalogPanel<T> extends JPanel implements Reloadable {

    Prompts prompts = Prompts.DIALOGS;
    /** The row being edited, or null when adding. */
    T editing;

    final JTextField search = new JTextField(24);
    private final JButton find = new JButton("Find");
    private final JButton clear = new JButton("Clear");
    private final JButton add = new JButton("New");
    private final JButton save = new JButton("Save");
    private final JButton remove = new JButton("Remove");
    private final JLabel mode = new JLabel();
    private final JPanel south = new JPanel(new BorderLayout(0, 6));
    private final RowsModel model;
    private final JTable table;
    private List<T> items = List.of();
    /** Counts loads started; only the newest answer is shown. Event thread only. */
    private int loadSeq;
    /** Work started and not yet finished; the panel is busy while it is above 0. Event thread only. */
    private int inFlight;
    private FormArea formArea;
    /** The panels whose forms share one height; just this one until {@link #matchFormHeights} says otherwise. */
    private CatalogPanel<?>[] peers = {this};
    private boolean filling;
    /** A row asked for by a save, to select once a load shows it; survives loads that a newer load replaces. */
    private Integer pendingId;
    private boolean pendingRefill;

    CatalogPanel(String searchLabel, RowsModel model, int... widths) {
        super(new BorderLayout(0, 8));
        this.model = model;
        table = new JTable(model);
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        search.setName("search");
        find.setName("find");
        clear.setName("clear");
        add.setName("new");
        save.setName("save");
        remove.setName("remove");
        mode.setName("mode");
        mode.setFont(mode.getFont().deriveFont(Font.BOLD));
        table.setName("table");
        table.setAutoCreateRowSorter(true);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setFillsViewportHeight(true);
        table.setRowHeight(22);
        for (int i = 0; i < widths.length; i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && !filling) {
                selectionChanged();
            }
        });
        wireButtons();
        setMnemonics();
        add(searchRow(searchLabel), BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
        south.add(mode, BorderLayout.NORTH);
        south.add(buttonRow(), BorderLayout.SOUTH);
        add(south, BorderLayout.SOUTH);
    }

    // ---- what the subclass provides

    /** Runs off the event thread. */
    abstract List<T> rows(String text) throws Exception;

    abstract Object[] cells(T item);

    abstract int idOf(T item);

    abstract void fill(T item);

    abstract void clearForm();

    abstract String addingText();

    abstract String editingText(T item);

    abstract String removeText(T item);

    /** Runs off the event thread. */
    abstract void deactivate(int id) throws Exception;

    /** Checks the form on the event thread, then saves in the background and calls {@link #load}. */
    abstract void save();

    /** Called on the event thread after each load, before the selection is restored. */
    void afterLoad() {
    }

    /** Called on the event thread when any piece of work has ended, shown or not. Tests use it to know when. */
    void workFinished() {
    }

    // ---- for the subclass

    final void setForm(JComponent form) {
        formArea = new FormArea(form);
        south.add(formArea, BorderLayout.CENTER);
        newRecord();
    }

    /** Makes these panels give their forms one height, the tallest of them; the panels do not know each other. */
    static void matchFormHeights(CatalogPanel<?>... panels) {
        for (CatalogPanel<?> panel : panels) {
            panel.peers = panels;
        }
    }

    /** The form, as tall as the tallest form among the peers. Asked fresh at every layout, so scale changes count. */
    private final class FormArea extends JPanel {
        private final JComponent form;

        FormArea(JComponent form) {
            super(new BorderLayout());
            this.form = form;
            add(form);
        }

        @Override
        public Dimension getPreferredSize() {
            int height = 0;
            for (CatalogPanel<?> peer : peers) {
                height = Math.max(height, peer.formHeight());
            }
            return new Dimension(form.getPreferredSize().width, height);
        }
    }

    private int formHeight() {
        return formArea == null ? 0 : formArea.form.getPreferredSize().height;
    }

    /** Refreshes the table from the current search text and keeps the row being edited selected. */
    @Override
    public final void reload() {
        load(null, false);
    }

    /**
     * Reloads, then selects the row with this ID; {@code refill} also copies it into the form. With a null ID
     * the row being edited stays selected. A newer load makes this one's answer (or failure) obsolete: it is
     * dropped, never shown, but the row it was asked to select is still selected by the load that replaces it.
     */
    final void load(Integer selectId, boolean refill) {
        if (selectId != null) {
            pendingId = selectId;
            pendingRefill = refill;
        }
        String text = search.getText();
        int mine = ++loadSeq;
        run(() -> rows(text), found -> {
            if (mine == loadSeq) {
                show(found);
            }
        }, error -> {
            if (mine == loadSeq) {
                pendingId = null; // the newest load failed for good: nothing is left to select
                prompts.error(this, error);
            }
        });
    }

    final <V> void run(Callable<V> work, Consumer<V> onSuccess) {
        run(work, onSuccess, error -> prompts.error(this, error));
    }

    final <V> void run(Callable<V> work, Consumer<V> onSuccess, Consumer<Throwable> onFailure) {
        inFlight++;
        updateButtons();
        Background.run(work, value -> {
            inFlight--;
            try {
                onSuccess.accept(value);
            } finally {
                finished();
            }
        }, error -> {
            inFlight--;
            try {
                onFailure.accept(error);
            } finally {
                finished();
            }
        });
    }

    private void finished() {
        updateButtons();
        workFinished();
    }

    /** Tells the user which field is wrong and puts the cursor there. The typed values stay. */
    final void reject(String field, String message) {
        prompts.invalid(this, message);
        Component bad = byName(this, field);
        if (bad != null) {
            bad.requestFocusInWindow();
        }
    }

    static Component byName(Container root, String name) {
        for (Component child : root.getComponents()) {
            if (name.equals(child.getName())) {
                return child;
            }
            if (child instanceof Container inner && byName(inner, name) instanceof Component found) {
                return found;
            }
        }
        return null;
    }

    // ---- internals

    private void show(List<T> found) {
        Integer selectId = pendingId != null ? pendingId : editing == null ? null : idOf(editing);
        boolean refill = pendingId != null && pendingRefill;
        pendingId = null;
        items = found;
        filling = true;
        model.setRows(found.stream().map(this::cells).toList());
        filling = false;
        afterLoad();
        int index = indexOf(selectId);
        if (index >= 0) {
            select(index, refill);
        } else if (refill) {
            newRecord();
        }
    }

    private int indexOf(Integer id) {
        for (int i = 0; id != null && i < items.size(); i++) {
            if (idOf(items.get(i)) == id) {
                return i;
            }
        }
        return -1;
    }

    private void select(int index, boolean refill) {
        int view = table.convertRowIndexToView(index);
        filling = true;
        table.setRowSelectionInterval(view, view);
        filling = false;
        table.scrollRectToVisible(table.getCellRect(view, 0, true));
        editing = items.get(index);
        if (refill) {
            fill(editing);
        }
        mode.setText(editingText(editing));
    }

    private void selectionChanged() {
        int view = table.getSelectedRow();
        if (view >= 0) {
            T item = items.get(table.convertRowIndexToModel(view));
            pendingId = null;
            if (editing == null || idOf(editing) != idOf(item)) {
                editing = item;
                fill(item);
                mode.setText(editingText(item));
            }
        }
        updateButtons();
    }

    private void newRecord() {
        pendingId = null;
        filling = true;
        table.clearSelection();
        filling = false;
        editing = null;
        clearForm();
        mode.setText(addingText());
        updateButtons();
    }

    private void removeSelected() {
        int view = table.getSelectedRow();
        if (view < 0) {
            return;
        }
        T item = items.get(table.convertRowIndexToModel(view));
        if (prompts.confirm(this, removeText(item))) {
            run(() -> {
                deactivate(idOf(item));
                return item;
            }, gone -> {
                newRecord();
                reload();
            });
        }
    }

    private void updateButtons() {
        boolean idle = inFlight == 0;
        for (JButton button : List.of(find, clear, add, save)) {
            button.setEnabled(idle);
        }
        remove.setEnabled(idle && table.getSelectedRow() >= 0);
    }

    private void wireButtons() {
        find.addActionListener(e -> reload());
        search.addActionListener(e -> reload());
        clear.addActionListener(e -> {
            search.setText("");
            reload();
        });
        add.addActionListener(e -> newRecord());
        save.addActionListener(e -> save());
        remove.addActionListener(e -> removeSelected());
    }

    private JPanel searchRow(String text) {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        JLabel label = new JLabel(text);
        label.setDisplayedMnemonic('e');
        label.setLabelFor(search);
        row.add(label);
        row.add(search);
        row.add(find);
        row.add(clear);
        return row;
    }

    private JPanel buttonRow() {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        row.add(add);
        row.add(save);
        row.add(remove);
        return row;
    }

    private void setMnemonics() {
        find.setMnemonic('F');
        clear.setMnemonic('l');
        add.setMnemonic('N');
        save.setMnemonic('S');
        remove.setMnemonic('R');
    }
}
