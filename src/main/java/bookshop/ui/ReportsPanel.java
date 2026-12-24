package bookshop.ui;

import bookshop.db.BookStore;
import bookshop.db.CustomerStore;
import bookshop.db.Days;
import bookshop.db.ReportStore;
import bookshop.db.ReportStore.LowStockRow;
import bookshop.db.ReportStore.Totals;
import bookshop.export.CsvExport;
import bookshop.export.CsvFile;
import bookshop.model.ValidationException;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Font;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;

/** The Reports tab: sales totals for a date range, the low stock list, and CSV export. */
class ReportsPanel extends JPanel implements Reloadable {

    /** Whole days, both included. */
    record Span(LocalDate from, LocalDate to) {
    }

    record Query(Span span, int limit) {
    }

    record Snapshot(Totals totals, List<LowStockRow> low, int limit) {
    }

    private static final String[] HEADERS = {"ISBN", "Title", "Author", "Category", "Stock"};
    private static final Class<?>[] TYPES = {String.class, String.class, String.class, String.class, Integer.class};
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter ISO_DAY = DateTimeFormatter.ISO_LOCAL_DATE;

    Prompts prompts = Prompts.DIALOGS;
    FileChooser files = FileChooser.DIALOG;

    private final ReportStore reports;
    private final BookStore books;
    private final CustomerStore customers;

    private final JTextField from = named(new JTextField(DAY.format(LocalDate.now().withDayOfMonth(1)), 9), "from");
    private final JTextField to = named(new JTextField(DAY.format(LocalDate.now()), 9), "to");
    private final JTextField limit = named(new JTextField("5", 5), "limit");
    private final JButton show = button("Show", "find", 'S');
    private final JButton exportBooks = button("Export books\u2026", "exportBooks", 'B');
    private final JButton exportCustomers = button("Export customers\u2026", "exportCustomers", 'C');
    private final JButton exportSales = button("Export sales\u2026", "exportSales", 'a');
    private final JLabel salesCount = named(new JLabel("Sales: -"), "salesCount");
    private final JLabel booksSold = named(new JLabel("Books sold: -"), "booksSold");
    private final JLabel amount = named(new JLabel("Total: -"), "amount");
    private final JLabel empty = named(new JLabel(" "), "empty");
    private final RowsModel model = new RowsModel(HEADERS, TYPES);
    private final JTable table = new JTable(model);

    /** Counts loads started; only the newest answer is shown. Event thread only. */
    private int loadSeq;
    /** Work started and not yet finished; the panel is busy while it is above 0. Event thread only. */
    private int inFlight;

    ReportsPanel(ReportStore reports, BookStore books, CustomerStore customers) {
        super(new BorderLayout(0, 8));
        this.reports = reports;
        this.books = books;
        this.customers = customers;
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        add(totalsSection(), BorderLayout.NORTH);
        add(lowStockSection(), BorderLayout.CENTER);
        add(exportSection(), BorderLayout.SOUTH);
        wire();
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

    private static JLabel label(String text, char mnemonic, Component target) {
        JLabel label = new JLabel(text);
        label.setDisplayedMnemonic(mnemonic);
        label.setLabelFor(target);
        return label;
    }

    private static JPanel row(Component... parts) {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        for (Component part : parts) {
            row.add(part);
        }
        return row;
    }

    private static JPanel section(String title, boolean stacked) {
        JPanel box = new JPanel();
        box.setLayout(stacked ? new BoxLayout(box, BoxLayout.Y_AXIS) : new BorderLayout(0, 6));
        box.setBorder(BorderFactory.createTitledBorder(title));
        return box;
    }

    private JPanel totalsSection() {
        for (JLabel figure : List.of(salesCount, booksSold, amount)) {
            figure.setFont(figure.getFont().deriveFont(Font.BOLD));
        }
        JPanel box = section("Sales totals", true);
        box.add(row(label("From (dd/MM/yyyy):", 'F', from), from, label("To:", 'T', to), to, show));
        box.add(row(salesCount, booksSold, amount));
        box.add(row(new JLabel("Voided sales are not counted.")));
        return box;
    }

    private JPanel lowStockSection() {
        table.setName("table");
        table.setAutoCreateRowSorter(true);
        table.setFillsViewportHeight(true);
        table.setRowHeight(22);
        int[] widths = {120, 300, 200, 140, 60};
        for (int i = 0; i < widths.length; i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }
        JPanel top = new JPanel();
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        top.add(row(label("Show books with stock at or below", 'L', limit), limit));
        top.add(row(empty));
        JPanel box = section("Low stock", false);
        box.add(top, BorderLayout.NORTH);
        box.add(new JScrollPane(table), BorderLayout.CENTER);
        return box;
    }

    private JPanel exportSection() {
        JPanel box = section("Export to CSV", true);
        box.add(row(exportBooks, exportCustomers, exportSales));
        return box;
    }

    private void wire() {
        show.addActionListener(e -> ask());
        from.addActionListener(e -> ask());
        to.addActionListener(e -> ask());
        limit.addActionListener(e -> ask());
        exportBooks.addActionListener(e -> export("books", CsvFile.suggestedName("books", LocalDate.now()), this::booksTable));
        exportCustomers.addActionListener(e -> export("customers", CsvFile.suggestedName("customers", LocalDate.now()), this::customersTable));
        exportSales.addActionListener(e -> exportSalesCsv());
    }

    // ---- loading

    /** Called on the event thread when any piece of work has ended, shown or not. Tests use it to know when. */
    void workFinished() {
    }

    /** Runs off the event thread. */
    Snapshot snapshot(Query query) throws SQLException {
        return new Snapshot(reports.totals(query.span().from(), query.span().to()),
                reports.lowStock(query.limit()), query.limit());
    }

    private Span span() {
        LocalDate first = Days.parseFrom(from.getText());
        LocalDate last = Days.parseTo(to.getText());
        Days.range(first, last);
        return new Span(first, last);
    }

    private Query query() {
        return new Query(span(), ReportStore.parseLimit(limit.getText()));
    }

    /** Show or Enter: nothing while busy; otherwise explain what is wrong with the typed text, otherwise reload. */
    private void ask() {
        if (inFlight > 0) {
            return;
        }
        try {
            query();
        } catch (ValidationException e) {
            reject(e);
            return;
        }
        reload();
    }

    /** Reloads from what is typed now. Text that is not valid is left alone without a message: the old figures stay. */
    @Override
    public void reload() {
        Query query;
        try {
            query = query();
        } catch (ValidationException e) {
            return;
        }
        int mine = ++loadSeq;
        run(() -> snapshot(query), shot -> {
            if (mine == loadSeq) {
                show(shot);
            }
        }, error -> {
            if (mine == loadSeq) {
                prompts.error(this, error);
            }
        });
    }

    private void show(Snapshot shot) {
        salesCount.setText("Sales: " + shot.totals().sales());
        booksSold.setText("Books sold: " + shot.totals().books());
        amount.setText("Total: RM " + shot.totals().amount().toPlainString());
        model.setRows(shot.low().stream().map(r -> new Object[] {r.isbn(), r.title(), r.author(), r.category(),
            r.stock()}).toList());
        empty.setText(shot.low().isEmpty() ? "No books at or below " + shot.limit() + "." : " ");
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

    private void updateButtons() {
        boolean idle = inFlight == 0;
        for (Component part : List.of(show, exportBooks, exportCustomers, exportSales)) {
            part.setEnabled(idle);
        }
    }

    // ---- export

    private CsvExport.Table booksTable() throws SQLException {
        return CsvExport.books(books.search(""));
    }

    private CsvExport.Table customersTable() throws SQLException {
        return CsvExport.customers(customers.search(""));
    }

    private void exportSalesCsv() {
        Span days;
        try {
            days = span();
        } catch (ValidationException e) {
            reject(e);
            return;
        }
        String name = CsvFile.withCsvExtension(
                "sales-" + ISO_DAY.format(days.from()) + "-to-" + ISO_DAY.format(days.to()));
        export("sales in that date range", name, () -> CsvExport.sales(reports.saleLines(days.from(), days.to())));
    }

    /**
     * Read, ask where to save, check for the file, ask to replace, write, tell. The panel stays busy for the whole
     * chain: every way out of it calls {@link #end}.
     */
    private void export(String what, String suggested, Callable<CsvExport.Table> read) {
        inFlight++;
        updateButtons();
        chain(read, table -> {
            if (table.rows().isEmpty()) {
                prompts.info(this, "There are no " + what + " to export.");
                end();
            } else {
                choose(suggested, table);
            }
        });
    }

    private void choose(String suggested, CsvExport.Table table) {
        Optional<Path> target;
        try {
            target = files.save(this, suggested)
                    .map(c -> c.resolveSibling(CsvFile.withCsvExtension(c.getFileName().toString())));
        } catch (InvalidPathException e) {
            prompts.invalid(this, "That file name is not allowed. Choose another name.");
            end();
            return;
        }
        if (target.isEmpty()) {
            end();
            return;
        }
        Path path = target.get();
        chain(() -> Files.exists(path), exists -> write(path, table, exists));
    }

    private void write(Path target, CsvExport.Table table, boolean exists) {
        if (exists && !prompts.confirm(this, target.getFileName() + " already exists. Replace it?")) {
            end();
            return;
        }
        chain(() -> CsvFile.write(target, table.header(), table.rows(), exists), count -> {
            prompts.info(this, "Saved " + count + (count == 1 ? " row" : " rows") + " to " + target.toAbsolutePath() + ".");
            end();
        });
    }

    /** One step of the export: off the event thread, then {@code next} on it, which must hand on or call end(). */
    private <V> void chain(Callable<V> work, Consumer<V> next) {
        Background.run(work, value -> {
            try {
                next.accept(value);
            } catch (RuntimeException e) {
                end();
                throw e;
            }
        }, error -> {
            try {
                prompts.error(this, error);
            } finally {
                end();
            }
        });
    }

    private void end() {
        inFlight--;
        finished();
    }

    /** Tells the user what is wrong and puts the cursor on the field. The typed text stays. */
    private void reject(ValidationException e) {
        prompts.invalid(this, e.getMessage());
        Component bad = CatalogPanel.byName(this, e.field());
        if (bad != null) {
            bad.requestFocusInWindow();
        }
    }
}
