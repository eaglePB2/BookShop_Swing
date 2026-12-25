package bookshop.ui;

import static bookshop.ui.Ui.button;
import static bookshop.ui.Ui.label;
import static bookshop.ui.Ui.named;
import static bookshop.ui.Ui.row;
import static bookshop.ui.Ui.table;

import bookshop.db.BookStore;
import bookshop.db.CustomerStore;
import bookshop.db.SaleStore;
import bookshop.model.Book;
import bookshop.model.Customer;
import bookshop.model.SaleRow;
import bookshop.model.SaleSearch;
import bookshop.model.Staff;
import bookshop.model.ValidationException;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.DefaultCellEditor;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.border.Border;
import javax.swing.table.DefaultTableCellRenderer;

/** The Sales tab: find and void sales, and type a new sale that survives tab switches until saved or reset. */
class SalesPanel extends WorkPanel {

    /**
     * What one refresh shows: the active customers and books, and the sales for the current search. When the
     * search text is not valid, {@code sales} is null and {@code searchError} says why; the rest is still fresh.
     */
    record Snapshot(List<SaleRow> sales, String searchError, List<Customer> customers, List<Book> books) {
    }

    private static final String[] HEADERS = {
        "Sale ID", "Customer ID", "Name", "Date", "Details", "Amount (RM)", "Status"};
    private static final Class<?>[] TYPES = {Integer.class, Integer.class, String.class, OffsetDateTime.class,
        String.class, BigDecimal.class, String.class};
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final SaleStore sales;
    private final CustomerStore customers;
    private final BookStore books;
    private final Staff staff;

    private final JTextField search = named(new JTextField(24), "search");
    private final JRadioButton byName = radio("Name", "byName", 'N');
    private final JRadioButton byCustomer = radio("Customer ID", "byCustomer", 'u');
    private final JRadioButton byDate = radio("Date (dd/MM/yyyy)", "byDate", 'D');
    private final JButton find = button("Find", "find", 'F');
    private final JButton clear = button("Clear", "clear", 'l');
    private final JButton voidSale = button("Void sale", "void", 'V');
    private final JButton addLine = button("Add line", "addLine", 'A');
    private final JButton removeLine = button("Remove line", "removeLine", 'R');
    private final JButton saveSale = button("Save sale", "saveSale", 'S');
    private final JButton reset = button("Reset", "reset", 'e');
    private final RowsModel model = new RowsModel(HEADERS, TYPES, 0, 1);
    private final JTable table = new JTable(model);
    private final NewSaleLines lines = new NewSaleLines(this::idle);
    private final JTable linesTable = new JTable(lines.model);
    private final PickerBox<Customer> customerBox = new PickerBox<>("customer", Customer::id,
            c -> c.id() + " - " + c.name());
    private final PickerBox<Book> bookBox = new PickerBox<>("book", Book::id,
            b -> b.isbn() + " - " + b.title() + " (RM " + b.price().toPlainString() + ", stock " + b.stock() + ")");
    private final JTextField quantity = named(new JTextField("1", 5), "quantity");
    private final JLabel total = named(new JLabel(), "total");
    private final JTextArea searchMessage = messageSpot("searchMessage", 6, 1);
    private final JTextArea saleMessage = messageSpot("saleMessage", 6, 2);

    private List<SaleRow> items = List.of();
    private boolean filling;
    /** A sale to select once a load shows it; survives loads that a newer load replaces. */
    private Integer pendingId;
    /** Why the last save was refused; told to the user together with what the next load finds. */
    private String pendingNotice;
    /**
     * The user pressed Find or Enter and has not yet had an answer. An invalid search text is explained only
     * then, so a tab change or a failed save never repeats it. Kept by loads that a newer load replaces.
     */
    private boolean searchAsked;

    SalesPanel(SaleStore sales, CustomerStore customers, BookStore books, Staff staff) {
        this.sales = sales;
        this.customers = customers;
        this.books = books;
        this.staff = staff;
        JPanel north = new JPanel(new BorderLayout());
        north.add(searchRow(), BorderLayout.NORTH);
        north.add(searchMessage, BorderLayout.CENTER);
        add(north, BorderLayout.NORTH);
        add(salesList(), BorderLayout.CENTER);
        add(newSale(), BorderLayout.SOUTH);
        wire();
        showTotal();
        updateButtons();
    }

    // ---- layout

    private static JRadioButton radio(String text, String name, char mnemonic) {
        JRadioButton radio = named(new JRadioButton(text), name);
        radio.setMnemonic(mnemonic);
        return radio;
    }

    /** A label of one width, so the fields of the rows below it line up. */
    private static JLabel alignedLabel(String text, char mnemonic, Component target) {
        JLabel label = label(text, mnemonic, target);
        label.setPreferredSize(new Dimension(75, label.getPreferredSize().height));
        return label;
    }

    private JPanel searchRow() {
        byName.setSelected(true);
        ButtonGroup group = new ButtonGroup();
        for (JRadioButton radio : List.of(byName, byCustomer, byDate)) {
            group.add(radio);
        }
        return row(FlowLayout.LEFT, label("Search:", 'h', search), search, byName, byCustomer, byDate, find, clear);
    }

    private JPanel salesList() {
        table(table, "table", 60, 90, 160, 120, 330, 90, 70);
        table.setAutoCreateRowSorter(true);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setDefaultRenderer(OffsetDateTime.class, new DefaultTableCellRenderer() {
            @Override
            protected void setValue(Object value) {
                setText(value == null ? "" : WHEN.format(((OffsetDateTime) value).atZoneSameInstant(ZoneId.systemDefault())));
            }
        });
        JPanel list = new JPanel(new BorderLayout(0, 6));
        list.add(new JScrollPane(table), BorderLayout.CENTER);
        list.add(row(FlowLayout.RIGHT, voidSale), BorderLayout.SOUTH);
        return list;
    }

    private JPanel newSale() {
        total.setFont(total.getFont().deriveFont(Font.BOLD));
        table(linesTable, "lines", 110, 280, 50, 90, 110, 160);
        linesTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        linesTable.setPreferredScrollableViewportSize(new Dimension(800, 88));
        linesTable.getColumnModel().getColumn(NewSaleLines.QTY).setCellEditor(new QtyEditor());
        JPanel pickers = new JPanel(new GridLayout(0, 1, 0, 4));
        JLabel qty = label("Qty:", 'Q', quantity);
        pickers.add(row(FlowLayout.LEFT, alignedLabel("Customer:", 'C', customerBox.filter), customerBox));
        pickers.add(row(FlowLayout.LEFT, alignedLabel("Book:", 'B', bookBox.filter), bookBox, qty, quantity, addLine));
        JPanel box = new JPanel(new BorderLayout(0, 6));
        box.setBorder(BorderFactory.createTitledBorder("New sale"));
        JPanel top = new JPanel(new BorderLayout());
        top.add(pickers, BorderLayout.NORTH);
        top.add(saleMessage, BorderLayout.CENTER);
        box.add(top, BorderLayout.NORTH);
        box.add(new JScrollPane(linesTable), BorderLayout.CENTER);
        box.add(row(FlowLayout.RIGHT, removeLine, total, reset, saveSale), BorderLayout.SOUTH);
        return box;
    }

    private void wire() {
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && !filling) {
                pendingId = table.getSelectedRow() >= 0 ? null : pendingId;
                updateButtons();
            }
        });
        linesTable.getSelectionModel().addListSelectionListener(e -> updateButtons());
        find.addActionListener(e -> ask());
        search.addActionListener(e -> ask());
        clear.addActionListener(e -> {
            clearMessageIn(searchMessage);
            search.setText("");
            reload();
        });
        voidSale.addActionListener(e -> voidSelected());
        addLine.addActionListener(e -> addLine());
        removeLine.addActionListener(e -> removeLine());
        saveSale.addActionListener(e -> saveSale());
        reset.addActionListener(e -> reset());
    }

    // ---- work

    /** Runs off the event thread. A bad search text does not stop the pickers and prices from refreshing. */
    Snapshot snapshot(SaleSearch find) throws SQLException {
        List<SaleRow> found = null;
        String searchError = null;
        try {
            found = sales.search(find);
        } catch (ValidationException e) {
            searchError = e.getMessage();
        }
        return new Snapshot(found, searchError, customers.search(""), books.search(""));
    }

    /** Find or Enter: reload, and explain the search text if it is not valid. */
    private void ask() {
        clearMessageIn(searchMessage);
        searchAsked = true;
        reload();
    }

    /** One background load of the sales for the current search plus the pickers' data. */
    @Override
    public void reload() {
        SaleSearch find = new SaleSearch(byDate.isSelected() ? SaleSearch.Kind.DATE
                : byCustomer.isSelected() ? SaleSearch.Kind.CUSTOMER_ID : SaleSearch.Kind.NAME, search.getText());
        newest(() -> snapshot(find), this::show, this::loadFailed);
    }

    /** A Qty cell being edited is committed first, so lines are never rebuilt under an open editor. */
    @Override
    void beforeWork() {
        finishEdit();
    }

    /** The newest load failed for good: nothing is left to select, and the save notice is not lost. */
    private void loadFailed(Throwable error) {
        pendingId = null;
        searchAsked = false;
        if (pendingNotice != null) {
            prompts.invalid(this, pendingNotice);
            pendingNotice = null;
        }
        prompts.error(this, error);
    }

    @Override
    JTextArea spotFor(String field) {
        return "search".equals(field) ? searchMessage : saleMessage;
    }

    /** Pop-up: things that changed elsewhere. On the page: the search text, if the user asked and it is wrong. */
    private void show(Snapshot shot) {
        List<String> news = new ArrayList<>();
        if (pendingNotice != null) {
            news.add(pendingNotice);
            pendingNotice = null;
        }
        boolean searchWrong = shot.searchError() != null && searchAsked;
        searchAsked = false;
        quietly(() -> showAll(shot, news));
        if (!news.isEmpty()) {
            prompts.invalid(this, String.join("\n", news));
        }
        if (searchWrong) {
            reject("search", shot.searchError() + " The list shows the last result.");
        }
    }

    private void showAll(Snapshot shot, List<String> news) {
        showSales(shot.sales());
        Integer chosen = customerBox.selectedId();
        customerBox.setItems(shot.customers());
        if (chosen != null && !customerBox.has(chosen)) {
            customerBox.reset();
            news.add("The customer chosen for this sale was removed. Choose another customer.");
        }
        bookBox.setItems(shot.books().stream().filter(b -> b.stock() > 0).toList());
        news.addAll(lines.refresh(shot.books()));
        showTotal();
    }

    /** A null list means the search text was not valid: the last list stays. */
    private void showSales(List<SaleRow> found) {
        if (found == null) {
            pendingId = null;
            return;
        }
        Integer keep = pendingId != null ? pendingId : selectedId();
        pendingId = null;
        items = found;
        filling = true;
        model.setRows(found.stream().map(SalesPanel::cells).toList());
        for (int i = 0; i < found.size(); i++) {
            if (keep != null && found.get(i).id() == keep) {
                int view = table.convertRowIndexToView(i);
                table.setRowSelectionInterval(view, view);
                table.scrollRectToVisible(table.getCellRect(view, 0, true));
            }
        }
        filling = false;
        updateButtons();
    }

    private static Object[] cells(SaleRow s) {
        return new Object[] {s.id(), s.customerId(), s.customerName(), s.soldAt(), s.details(), s.total(),
            s.voided() ? "VOIDED" : "Active"};
    }

    private SaleRow selected() {
        int view = table.getSelectedRow();
        return view < 0 ? null : items.get(table.convertRowIndexToModel(view));
    }

    private Integer selectedId() {
        SaleRow sale = selected();
        return sale == null ? null : sale.id();
    }

    // ---- actions

    private void voidSelected() {
        SaleRow sale = selected();
        if (sale == null || !prompts.confirm(this, "Void sale " + sale.id() + " for " + sale.customerName()
                + " (RM " + sale.total().toPlainString() + ")?\nThe books go back into stock.")) {
            return;
        }
        run(() -> sales.voidSale(sale.id()), voided -> {
            if (!voided) {
                prompts.invalid(this, "Sale " + sale.id() + " was already voided.");
            }
            reload();
        });
    }

    private void addLine() {
        if (!finishEdit()) {
            return;
        }
        Book book = bookBox.selected();
        if (book == null) {
            reject("bookFilter", "Choose a book to add.");
            return;
        }
        String typed = quantity.getText().strip();
        if (!typed.matches("\\d{1,9}") || Integer.parseInt(typed) < 1) {
            reject("quantity", "The quantity must be a whole number of 1 or more.");
            return;
        }
        String problem = lines.add(book, Integer.parseInt(typed));
        if (problem != null) {
            reject("quantity", problem);
            return;
        }
        clearMessage();
        quantity.setText("1");
        showTotal();
    }

    private void removeLine() {
        finishEdit();
        int row = linesTable.getSelectedRow();
        if (row >= 0) {
            clearMessage();
            lines.remove(row);
            showTotal();
        }
    }

    private void saveSale() {
        if (!finishEdit()) {
            return;
        }
        Customer customer = customerBox.selected();
        if (customer == null) {
            reject("customerFilter", "Choose a customer.");
        } else if (lines.isEmpty()) {
            reject("bookFilter", "Add at least one book to the sale.");
        } else if (lines.hasBlocked()) {
            reject("lines", "Some lines cannot be sold (see the Note column). Remove them or fix the quantity first.");
        } else {
            clearMessage();
            var inputs = lines.inputs();
            run(() -> sales.save(customer.id(), staff.id(), inputs), this::saved, this::saveFailed);
        }
    }

    private void saved(int saleId) {
        lines.clear();
        quantity.setText("1");
        customerBox.reset();
        search.setText("");
        showTotal();
        pendingId = saleId;
        reload();
    }

    /** Keeps the lines and customer, shows why, and refreshes prices and stock so the lines can be fixed. */
    private void saveFailed(Throwable error) {
        if (error instanceof SaleStore.SaleRefusedException) {
            pendingNotice = error.getMessage() + "\nNothing was saved. Your lines are kept; change or remove "
                    + "the ones marked, then save again.";
            reload();
        } else {
            prompts.error(this, error);
        }
    }

    private void reset() {
        finishEdit();
        if (lines.isEmpty() || prompts.confirm(this, "Discard the customer and the lines of this sale?")) {
            clearMessage();
            lines.clear();
            quantity.setText("1");
            customerBox.reset();
            showTotal();
        }
    }

    // ---- small helpers

    private void showTotal() {
        total.setText("Total: RM " + lines.total().toPlainString());
    }

    /**
     * Commits the Qty cell being edited, through the same check as typing Enter. If the typed value is refused
     * (a message was shown) the editor is closed and the old value stays; returns false then. Called before any
     * work starts, so lines are never rebuilt under an open editor, and cell editing is refused while busy.
     */
    private boolean finishEdit() {
        if (!linesTable.isEditing()) {
            return true;
        }
        var editor = linesTable.getCellEditor();
        if (editor.stopCellEditing()) {
            return true;
        }
        editor.cancelCellEditing();
        return false;
    }

    /** The Qty cell editor. It remembers the book, not the row, and checks the number against the line's stock. */
    private final class QtyEditor extends DefaultCellEditor {
        private int bookId;
        private final Border plain;

        QtyEditor() {
            super(named(new JTextField(), "qtyEditor"));
            ((JTextField) getComponent()).setHorizontalAlignment(JTextField.RIGHT);
            plain = ((JTextField) getComponent()).getBorder();
        }

        @Override
        public Component getTableCellEditorComponent(JTable table, Object value, boolean selected, int row, int column) {
            bookId = lines.bookIdAt(row);
            ColumnAlignment.alignEditor((JTextField) getComponent(), plain, table, column);
            return super.getTableCellEditorComponent(table, value, selected, row, column);
        }

        /** A typing mistake goes on the page; a line that changed under the editor is a pop-up and closes it. */
        private void refuse(NewSaleLines.Refusal refusal) {
            if (refusal.changedElsewhere()) {
                prompts.invalid(SalesPanel.this, refusal.text());
                cancelCellEditing();
            } else {
                reject("lines", refusal.text());
            }
        }

        @Override
        public boolean stopCellEditing() {
            NewSaleLines.Refusal refusal = lines.setQuantity(bookId, ((JTextField) getComponent()).getText());
            if (refusal != null) {
                refuse(refusal);
                return false;
            }
            clearMessage();
            showTotal();
            cancelCellEditing(); // the number is already applied
            return true;
        }
    }

    @Override
    void updateButtons() {
        boolean idle = idle();
        for (JButton button : List.of(find, clear, addLine, saveSale, reset)) {
            button.setEnabled(idle);
        }
        SaleRow sale = selected();
        voidSale.setEnabled(idle && sale != null && !sale.voided());
        removeLine.setEnabled(idle && linesTable.getSelectedRow() >= 0);
    }
}
