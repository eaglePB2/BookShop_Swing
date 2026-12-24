package bookshop.ui;

import bookshop.model.Book;
import bookshop.model.SaleLineInput;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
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

    final RowsModel model = new RowsModel(new String[] {"ISBN", "Title", "Qty", "Price (RM)", "Line total (RM)", "Note"},
            new Class<?>[] {String.class, String.class, Integer.class, BigDecimal.class, BigDecimal.class, String.class});
    private List<Line> lines = List.of();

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
            Line now = recheck(old, byId.get(old.bookId()));
            if (!now.note().isEmpty() && (!now.note().equals(old.note()) || now.price().compareTo(old.price()) != 0)) {
                news.add(now.title() + ": " + now.note()
                        + (PRICE_CHANGED.equals(now.note()) ? " to RM " + now.price().toPlainString() : "") + ".");
            }
            next.add(now);
        }
        set(next);
        return news;
    }

    private static Line recheck(Line old, Book book) {
        int stock = book == null ? 0 : book.stock();
        BigDecimal price = book == null ? old.price() : book.price();
        String note = PRICE_CHANGED.equals(old.note()) ? old.note() : "";
        if (old.quantity() > stock) {
            note = stock == 0 ? "no longer available" : "only " + stock + " left";
        } else if (price.compareTo(old.price()) != 0) {
            note = PRICE_CHANGED;
        }
        return new Line(old.bookId(), old.isbn(), old.title(), old.quantity(), price, stock, note);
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
        model.setRows(next.stream().map(Line::cells).toList());
    }
}
