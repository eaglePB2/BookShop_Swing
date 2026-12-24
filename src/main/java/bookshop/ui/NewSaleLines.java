package bookshop.ui;

import bookshop.model.Book;
import bookshop.model.SaleLineInput;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.stream.Collectors;

/** The books on the sale being typed. They stay valid or flagged against the latest stock and prices. */
final class NewSaleLines {

    static final String PRICE_CHANGED = "price changed";

    /** One book on the sale; {@code price} is the price shown, {@code stock} what could be sold when last checked. */
    record Line(int bookId, String isbn, String title, int quantity, BigDecimal price, int stock, String note) {

        boolean blocked() {
            return quantity > stock;
        }

        BigDecimal total() {
            return price.multiply(BigDecimal.valueOf(quantity));
        }

        Object[] cells() {
            return new Object[] {isbn, title, quantity, price, total(), note};
        }
    }

    static final int QTY = 2;

    final RowsModel model;
    private List<Line> lines = List.of();
    /** Books whose new price has not yet been reported to the user; Save waits until it has been. */
    private final Set<Integer> unannounced = new HashSet<>();

    /** Only the Qty cell can be edited, and only while {@code idle} says no work is running. */
    NewSaleLines(BooleanSupplier idle) {
        model = new RowsModel(new String[] {"ISBN", "Title", "Qty", "Price (RM)", "Line total (RM)", "Note"},
                new Class<?>[] {String.class, String.class, Integer.class, BigDecimal.class, BigDecimal.class,
                    String.class}) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return column == QTY && idle.getAsBoolean();
            }
        };
    }

    /** Adds the book, or adds to its line. Returns why not, or null. */
    String add(Book book, int quantity) {
        Line old = lines.stream().filter(l -> l.bookId() == book.id()).findFirst().orElse(null);
        int already = old == null ? 0 : old.quantity();
        if (quantity + already > book.stock()) {
            return "\"" + book.title() + "\": only " + book.stock() + " in stock"
                    + (already > 0 ? ", and " + already + " already in the list." : ".");
        }
        List<Line> next = new ArrayList<>(lines);
        if (old == null) {
            next.add(new Line(book.id(), book.isbn(), book.title(), quantity, book.price(), book.stock(), ""));
        } else {
            next.set(next.indexOf(old), new Line(old.bookId(), old.isbn(), old.title(), quantity + already,
                    old.price(), book.stock(), old.note()));
        }
        set(next);
        return null;
    }

    /** Checks every line against the active books as they are now; returns what the user must be told. */
    List<String> refresh(List<Book> books) {
        Map<Integer, Book> byId = books.stream().collect(Collectors.toMap(Book::id, Function.identity()));
        List<String> news = new ArrayList<>();
        List<Line> next = new ArrayList<>();
        for (Line old : lines) {
            next.add(recheck(old, byId.get(old.bookId()), news));
        }
        set(next);
        return news;
    }

    /** The line against its book now. A new shortage and a new price are both added to {@code news}. */
    private Line recheck(Line old, Book book, List<String> news) {
        int stock = book == null ? 0 : book.stock();
        BigDecimal price = book == null ? old.price() : book.price();
        boolean repriced = price.compareTo(old.price()) != 0;
        String shortage = shortage(old.quantity(), stock);
        List<String> told = new ArrayList<>();
        if (!shortage.isEmpty() && !shortage.equals(shortage(old.quantity(), old.stock()))) {
            told.add(shortage);
        }
        if (repriced) {
            unannounced.add(old.bookId());
            told.add(PRICE_CHANGED + " to RM " + price.toPlainString());
        }
        if (!told.isEmpty()) {
            news.add(old.title() + ": " + String.join(", ", told) + ".");
        }
        return new Line(old.bookId(), old.isbn(), old.title(), old.quantity(), price, stock,
                note(old.quantity(), stock, repriced || old.note().contains(PRICE_CHANGED)));
    }

    private static String shortage(int quantity, int stock) {
        return quantity <= stock ? "" : stock == 0 ? "no longer available" : "only " + stock + " left";
    }

    /** The Note column: the stock problem and the price change, both while they apply. */
    private static String note(int quantity, int stock, boolean priceChanged) {
        String shortage = shortage(quantity, stock);
        return !priceChanged ? shortage : shortage.isEmpty() ? PRICE_CHANGED : shortage + "; " + PRICE_CHANGED;
    }

    /** Sets the quantity of the line of this book from typed text. Returns why not (the old value stays), or null. */
    String setQuantity(int bookId, String typed) {
        Line old = lines.stream().filter(l -> l.bookId() == bookId).findFirst().orElse(null);
        if (old == null) {
            return "That book is no longer on the sale.";
        }
        String text = typed.strip();
        if (old.stock() < 1) {
            return "\"" + old.title() + "\": no stock left. Remove the line instead.";
        }
        if (!text.matches("\\d{1,9}") || Integer.parseInt(text) < 1 || Integer.parseInt(text) > old.stock()) {
            return "\"" + old.title() + "\": the quantity must be a whole number from 1 to " + old.stock()
                    + " (" + old.stock() + " in stock).";
        }
        int quantity = Integer.parseInt(text);
        List<Line> next = new ArrayList<>(lines);
        next.set(lines.indexOf(old), new Line(old.bookId(), old.isbn(), old.title(), quantity, old.price(), old.stock(),
                note(quantity, old.stock(), old.note().contains(PRICE_CHANGED))));
        set(next);
        return null;
    }

    int bookIdAt(int row) {
        return lines.get(row).bookId();
    }

    boolean hasUnannounced() {
        return !unannounced.isEmpty();
    }

    /** What to tell the user about the new prices not yet reported. */
    String priceNotice() {
        return lines.stream().filter(l -> unannounced.contains(l.bookId()))
                .map(l -> l.title() + ": price changed to RM " + l.price().toPlainString())
                .collect(Collectors.joining("\n", "", "\nCheck the new prices, then save again."));
    }

    /** The user has been told: the prices may be saved. */
    void told() {
        unannounced.clear();
    }

    void remove(int index) {
        List<Line> next = new ArrayList<>(lines);
        next.remove(index);
        set(next);
    }

    void clear() {
        set(List.of());
    }

    boolean isEmpty() {
        return lines.isEmpty();
    }

    boolean hasBlocked() {
        return lines.stream().anyMatch(Line::blocked);
    }

    BigDecimal total() {
        return lines.stream().map(Line::total).reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
    }

    List<SaleLineInput> inputs() {
        return lines.stream().map(l -> new SaleLineInput(l.bookId(), l.quantity(), l.price())).toList();
    }

    private void set(List<Line> next) {
        lines = next;
        unannounced.retainAll(next.stream().map(Line::bookId).toList());
        model.setRows(next.stream().map(Line::cells).toList());
    }
}
