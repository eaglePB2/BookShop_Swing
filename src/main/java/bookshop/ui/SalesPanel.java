package bookshop.ui;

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
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableCellRenderer;

/** The Sales tab: find and void sales, and type a new sale that survives tab switches until saved or reset. */
class SalesPanel extends JPanel implements Reloadable {

    /** What one refresh shows: sales for the current search, and the active customers and books. */
    record Snapshot(List<SaleRow> sales, List<Customer> customers, List<Book> books) {
    }

    private static final String[] HEADERS = {
        "Sale ID", "Customer ID", "Name", "Date", "Details", "Amount (RM)", "Status"};
    private static final Class<?>[] TYPES = {Integer.class, Integer.class, String.class, OffsetDateTime.class,
        String.class, BigDecimal.class, String.class};
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    Prompts prompts = Prompts.DIALOGS;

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
    private final RowsModel model = new RowsModel(HEADERS, TYPES);
    private final JTable table = new JTable(model);
    private final NewSaleLines lines = new NewSaleLines();
    private final JTable linesTable = new JTable(lines.model);
    private final PickerBox<Customer> customerBox = new PickerBox<>("customer", Customer::id,
            c -> c.id() + " - " + c.name());
    private final PickerBox<Book> bookBox = new PickerBox<>("book", Book::id,
            b -> b.isbn() + " - " + b.title() + " (RM " + b.price().toPlainString() + ", stock " + b.stock() + ")");
    private final JTextField quantity = named(new JTextField("1", 5), "quantity");
    private final JLabel total = named(new JLabel(), "total");

    private List<SaleRow> items = List.of();
    private boolean filling;
    /** Counts loads started; only the newest answer is shown. Event thread only. */
    private int loadSeq;
    /** Work started and not yet finished; the panel is busy while it is above 0. Event thread only. */
    private int inFlight;
    /** A sale to select once a load shows it; survives loads that a newer load replaces. */
    private Integer pendingId;
    /** Why the last save was refused; told to the user together with what the next load finds. */
    private String pendingNotice;

    SalesPanel(SaleStore sales, CustomerStore customers, BookStore books, Staff staff) {
        super(new BorderLayout(0, 8));
        this.sales = sales;
        this.customers = customers;
        this.books = books;
        this.staff = staff;
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        add(searchRow(), BorderLayout.NORTH);
        add(salesList(), BorderLayout.CENTER);
        add(newSale(), BorderLayout.SOUTH);
        wire();
        showTotal();
        updateButtons();
    }

    // ---- layout

    private static <C extends Component> C named(C component, String name) {
        component.setName(name);
        return component;
    }

    private static JButton button(String text, String name, char mnemonic) {
        JButton button = named(new JButton(text), name);
        button.setMnemonic(mnemonic);
        return button;
    }

    private static JRadioButton radio(String text, String name, char mnemonic) {
        JRadioButton radio = named(new JRadioButton(text), name);
        radio.setMnemonic(mnemonic);
        return radio;
    }

    private static JLabel label(String text, char mnemonic, Component target) {
        JLabel label = new JLabel(text);
        label.setDisplayedMnemonic(mnemonic);
        label.setLabelFor(target);
        label.setPreferredSize(new Dimension(75, label.getPreferredSize().height));
        return label;
    }

    private static JPanel row(int align, Component... parts) {
        JPanel row = new JPanel(new FlowLayout(align, 6, 0));
        for (Component part : parts) {
            row.add(part);
        }
        return row;
    }

    private JPanel searchRow() {
        byName.setSelected(true);
        ButtonGroup group = new ButtonGroup();
        for (JRadioButton radio : List.of(byName, byCustomer, byDate)) {
            group.add(radio);
        }
        JLabel label = new JLabel("Search:");
        label.setDisplayedMnemonic('h');
        label.setLabelFor(search);
        return row(FlowLayout.LEFT, label, search, byName, byCustomer, byDate, find, clear);
    }

    private JPanel salesList() {
        table.setName("table");
        table.setAutoCreateRowSorter(true);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setFillsViewportHeight(true);
        table.setRowHeight(22);
        int[] widths = {60, 90, 160, 120, 330, 90, 70};
        for (int i = 0; i < widths.length; i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }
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
        linesTable.setName("lines");
        linesTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        linesTable.setFillsViewportHeight(true);
        linesTable.setRowHeight(22);
        linesTable.setPreferredScrollableViewportSize(new Dimension(800, 88));
        int[] widths = {110, 280, 50, 90, 110, 160};
        for (int i = 0; i < widths.length; i++) {
            linesTable.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }
        JPanel pickers = new JPanel(new GridLayout(0, 1, 0, 4));
        JLabel qty = label("Qty:", 'Q', quantity);
        qty.setPreferredSize(null);
        pickers.add(row(FlowLayout.LEFT, label("Customer:", 'C', customerBox.filter), customerBox));
        pickers.add(row(FlowLayout.LEFT, label("Book:", 'B', bookBox.filter), bookBox, qty, quantity, addLine));
        JPanel box = new JPanel(new BorderLayout(0, 6));
        box.setBorder(BorderFactory.createTitledBorder("New sale"));
        box.add(pickers, BorderLayout.NORTH);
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
        find.addActionListener(e -> reload());
        search.addActionListener(e -> reload());
        clear.addActionListener(e -> {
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

    /** Called on the event thread when any piece of work has ended, shown or not. Tests use it to know when. */
    void workFinished() {
    }

    /** Runs off the event thread. */
    Snapshot snapshot(SaleSearch find) throws SQLException {
        return new Snapshot(sales.search(find), customers.search(""), books.search(""));
    }

    /** One background load of the sales for the current search plus the pickers' data. */
    @Override
    public void reload() {
        SaleSearch find = new SaleSearch(byDate.isSelected() ? SaleSearch.Kind.DATE
                : byCustomer.isSelected() ? SaleSearch.Kind.CUSTOMER_ID : SaleSearch.Kind.NAME, search.getText());
        int mine = ++loadSeq;
        run(() -> snapshot(find), shot -> {
            if (mine == loadSeq) {
                show(shot);
            }
        }, error -> {
            if (mine == loadSeq) {
                loadFailed(error);
            }
        });
    }

    private <V> void run(Callable<V> work, Consumer<V> onSuccess) {
        run(work, onSuccess, error -> prompts.error(this, error));
    }

    private <V> void run(Callable<V> work, Consumer<V> onSuccess, Consumer<Throwable> onFailure) {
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

    private void loadFailed(Throwable error) {
        pendingNotice = null;
        if (error instanceof ValidationException) {
            reject("search", error.getMessage());
        } else {
            prompts.error(this, error);
        }
    }

    private void show(Snapshot shot) {
        List<String> news = new ArrayList<>();
        if (pendingNotice != null) {
            news.add(pendingNotice);
            pendingNotice = null;
        }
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
        if (!news.isEmpty()) {
            prompts.invalid(this, String.join("\n", news));
        }
    }

    private void showSales(List<SaleRow> found) {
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
        quantity.setText("1");
        showTotal();
    }

    private void removeLine() {
        int row = linesTable.getSelectedRow();
        if (row >= 0) {
            lines.remove(row);
            showTotal();
        }
    }

    private void saveSale() {
        Customer customer = customerBox.selected();
        if (customer == null) {
            reject("customerFilter", "Choose a customer.");
        } else if (lines.isEmpty()) {
            reject("bookFilter", "Add at least one book to the sale.");
        } else if (lines.hasBlocked()) {
            reject("lines", "Some lines cannot be sold (see the Note column). Remove them or fix the quantity first.");
        } else {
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
        if (lines.isEmpty() || prompts.confirm(this, "Discard the customer and the lines of this sale?")) {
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

    /** Tells the user what is wrong and puts the cursor on the field. The typed values stay. */
    private void reject(String field, String message) {
        prompts.invalid(this, message);
        Component bad = CatalogPanel.byName(this, field);
        if (bad != null) {
            bad.requestFocusInWindow();
        }
    }

    private void updateButtons() {
        boolean idle = inFlight == 0;
        for (JButton button : List.of(find, clear, addLine, saveSale, reset)) {
            button.setEnabled(idle);
        }
        SaleRow sale = selected();
        voidSale.setEnabled(idle && sale != null && !sale.voided());
        removeLine.setEnabled(idle && linesTable.getSelectedRow() >= 0);
    }
}
