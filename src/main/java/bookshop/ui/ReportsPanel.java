package bookshop.ui;

import static bookshop.ui.Ui.button;
import static bookshop.ui.Ui.label;
import static bookshop.ui.Ui.named;
import static bookshop.ui.Ui.row;
import static bookshop.ui.Ui.table;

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
import java.awt.CardLayout;
import java.awt.Component;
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
import java.util.function.UnaryOperator;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/** The Reports tab: sales totals for a date range, the low stock list, and CSV export. */
class ReportsPanel extends WorkPanel {

    /** Whole days, both included. */
    record Span(LocalDate from, LocalDate to) {
    }

    record Query(Span span, int limit) {
    }

    record Snapshot(Totals totals, List<LowStockRow> low, int limit) {
    }

    private static final String[] HEADERS = {"ISBN", "Title", "Author", "Category", "Stock"};
    private static final Class<?>[] TYPES = {String.class, String.class, String.class, String.class, Integer.class};
    private static final DateTimeFormatter ISO_DAY = DateTimeFormatter.ISO_LOCAL_DATE;

    FileChooser files = FileChooser.DIALOG;
    /** The day the quick buttons count from, read at each click. */
    java.util.function.Supplier<LocalDate> today = LocalDate::now;

    private final ReportStore reports;
    private final BookStore books;
    private final CustomerStore customers;

    private final JTextField from = named(new JTextField(Days.format(LocalDate.now().withDayOfMonth(1)), 9), "from");
    private final JTextField to = named(new JTextField(Days.format(LocalDate.now()), 9), "to");
    private final JTextField limit = named(new JTextField("5", 5), "limit");
    private final JButton show = button("Show", "find", 'S');
    private final JButton showToday = button("Today", "today", 'y');
    private final JButton showThisMonth = button("This month", "thisMonth", 'M');
    private final JButton showLastMonth = button("Last month", "lastMonth", 'o');
    private final JButton exportBooks = button("Export books\u2026", "exportBooks", 'B');
    private final JButton exportCustomers = button("Export customers\u2026", "exportCustomers", 'C');
    private final JButton exportSales = button("Export sales\u2026", "exportSales", 'a');
    private final JLabel salesCount = named(new JLabel("Sales: -"), "salesCount");
    private final JLabel booksSold = named(new JLabel("Books sold: -"), "booksSold");
    private final JLabel amount = named(new JLabel("Total: -"), "amount");
    private final JLabel empty = named(new JLabel(" "), "empty");
    private final RowsModel model = new RowsModel(HEADERS, TYPES);
    private final JTable table = new JTable(model);
    private final JTextArea dateMessage = messageSpot("dateMessage", 6, 1);
    private final JTextArea limitMessage = messageSpot("limitMessage", 6, 1);

    ReportsPanel(ReportStore reports, BookStore books, CustomerStore customers) {
        this.reports = reports;
        this.books = books;
        this.customers = customers;
        add(totalsSection(), BorderLayout.NORTH);
        add(lowStockSection(), BorderLayout.CENTER);
        add(exportSection(), BorderLayout.SOUTH);
        wire();
        updateButtons();
    }

    // ---- layout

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
        box.add(dateMessage);
        box.add(row(showToday, showThisMonth, showLastMonth));
        box.add(row(salesCount, booksSold, amount));
        box.add(row(new JLabel("Voided sales are not counted.")));
        return box;
    }

    /** One line for two texts that are never needed together: the "No books" note, hidden while a limit mistake shows. */
    private JPanel noteOrMistake() {
        CardLayout cards = new CardLayout();
        JPanel line = new JPanel(cards);
        empty.setBorder(BorderFactory.createEmptyBorder(0, 6, 0, 0));
        empty.setVerticalAlignment(JLabel.TOP);
        line.add(empty, "note");
        line.add(limitMessage, "mistake");
        limitMessage.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                cards.show(line, limitMessage.getText().isEmpty() ? "note" : "mistake");
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                insertUpdate(e);
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
            }
        });
        return line;
    }

    private JPanel lowStockSection() {
        table(table, "table", 120, 300, 200, 140, 60);
        table.setAutoCreateRowSorter(true);
        JPanel top = new JPanel();
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        top.add(row(label("Show books with stock at or below", 'L', limit), limit));
        top.add(noteOrMistake());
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

    @Override
    JTextArea spotFor(String field) {
        return "limit".equals(field) ? limitMessage : dateMessage;
    }

    private void wire() {
        show.addActionListener(e -> ask());
        from.addActionListener(e -> ask());
        to.addActionListener(e -> ask());
        limit.addActionListener(e -> ask());
        showToday.addActionListener(e -> pick(day -> day, day -> day));
        showThisMonth.addActionListener(e -> pick(day -> day.withDayOfMonth(1), day -> day));
        showLastMonth.addActionListener(e -> pick(day -> day.minusMonths(1).withDayOfMonth(1),
                day -> day.withDayOfMonth(1).minusDays(1)));
        exportBooks.addActionListener(e -> export("books", CsvFile.suggestedName("books", LocalDate.now()), this::booksTable));
        exportCustomers.addActionListener(e -> export("customers", CsvFile.suggestedName("customers", LocalDate.now()), this::customersTable));
        exportSales.addActionListener(e -> exportSalesCsv());
    }

    // ---- loading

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
        if (!idle()) {
            return;
        }
        try {
            query();
        } catch (ValidationException e) {
            reject(e.field(), e.getMessage());
            return;
        }
        clearMessage();
        reload();
    }

    /** A quick button: fills both days, then the same path as Show (a bad limit is explained, old figures stay). */
    private void pick(UnaryOperator<LocalDate> first, UnaryOperator<LocalDate> last) {
        if (!idle()) {
            return;
        }
        LocalDate now = today.get();
        from.setText(Days.format(first.apply(now)));
        to.setText(Days.format(last.apply(now)));
        ask();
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
        newest(() -> snapshot(query), this::show, error -> prompts.error(this, error));
    }

    private void show(Snapshot shot) {
        salesCount.setText("Sales: " + shot.totals().sales());
        booksSold.setText("Books sold: " + shot.totals().books());
        amount.setText("Total: RM " + shot.totals().amount().toPlainString());
        model.setRows(shot.low().stream().map(r -> new Object[] {r.isbn(), r.title(), r.author(), r.category(),
            r.stock()}).toList());
        empty.setText(shot.low().isEmpty() ? "No books at or below " + shot.limit() + "." : " ");
    }

    @Override
    void updateButtons() {
        boolean idle = idle();
        for (Component part : List.of(show, showToday, showThisMonth, showLastMonth, exportBooks, exportCustomers, exportSales)) {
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
            reject(e.field(), e.getMessage());
            return;
        }
        clearMessageIn(dateMessage);
        String name = CsvFile.withCsvExtension(
                "sales-" + ISO_DAY.format(days.from()) + "-to-" + ISO_DAY.format(days.to()));
        export("sales in that date range", name, () -> CsvExport.sales(reports.saleLines(days.from(), days.to())));
    }

    /**
     * Read, ask where to save, check for the file, ask to replace, write, tell. The panel stays busy for the whole
     * chain: every way out of it calls {@link #end}.
     */
    private void export(String what, String suggested, Callable<CsvExport.Table> read) {
        begin();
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
}
