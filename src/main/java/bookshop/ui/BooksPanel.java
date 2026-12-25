package bookshop.ui;

import bookshop.db.BookStore;
import bookshop.db.RecordNotFoundException;
import bookshop.model.Book;
import bookshop.model.BookDraft;
import bookshop.model.BookInput;
import bookshop.model.Category;
import bookshop.model.ValidationException;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.List;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JComboBox;
import javax.swing.JTextField;

/** The Books tab. */
final class BooksPanel extends CatalogPanel<Book> {

    private static final String[] HEADERS = {"ISBN", "Title", "Author", "Category", "Year", "Price (RM)", "Stock"};
    private static final Class<?>[] TYPES = {
        String.class, String.class, String.class, String.class, Integer.class, BigDecimal.class, Integer.class};

    private final BookStore store;
    private final JTextField isbn = field("isbn", 12);
    private final JTextField title = field("title", 30);
    private final JTextField author = field("author", 30);
    private final JComboBox<Category> category = new JComboBox<>();
    private final JTextField year = field("year", 5);
    private final JTextField price = field("price", 8);
    private final JTextField stock = field("stock", 5);
    /** The stock the form showed when the book was loaded into it; the baseline for noticing other changes. */
    private int loadedStock;
    /** Written by the loading thread, read on the event thread once that load has finished. */
    private volatile List<Category> categories = List.of();

    BooksPanel(BookStore store) {
        super("Search ISBN, title or author:", new RowsModel(HEADERS, TYPES, 4),
                115, 340, 150, 190, 45, 85, 50);
        this.store = store;
        category.setName("category");
        FormGrid form = new FormGrid();
        form.field(0, "&ISBN", isbn, 1);
        form.field(2, "Cate&gory", category, 3);
        form.nextRow();
        form.field(0, "&Title", title, 5);
        form.nextRow();
        form.field(0, "&Author", author, 5);
        form.nextRow();
        form.field(0, "&Year", year, 1);
        form.field(2, "&Price (RM)", price, 1);
        form.field(4, "Sto&ck", stock, 1);
        setForm(form.build());
    }

    private static JTextField field(String name, int columns) {
        JTextField field = new JTextField(columns);
        field.setName(name);
        return field;
    }

    @Override
    List<Book> rows(String text) throws SQLException {
        categories = store.categories();
        return store.search(text);
    }

    @Override
    void afterLoad() {
        Object chosen = category.getSelectedItem();
        category.setModel(new DefaultComboBoxModel<>(categories.toArray(new Category[0])));
        if (chosen != null) {
            category.setSelectedItem(chosen);
        }
    }

    @Override
    Object[] cells(Book b) {
        return new Object[] {b.isbn(), b.title(), b.author(), b.categoryName(), b.publishYear(), b.price(), b.stock()};
    }

    @Override
    int idOf(Book book) {
        return book.id();
    }

    @Override
    void fill(Book b) {
        isbn.setText(b.isbn());
        title.setText(b.title());
        author.setText(b.author());
        category.setSelectedItem(new Category(b.categoryId(), b.categoryName()));
        year.setText(String.valueOf(b.publishYear()));
        price.setText(b.price().toPlainString());
        stock.setText(String.valueOf(b.stock()));
        loadedStock = b.stock();
    }

    @Override
    void clearForm() {
        for (JTextField field : List.of(isbn, title, author, year, price)) {
            field.setText("");
        }
        stock.setText("0");
        category.setSelectedIndex(category.getItemCount() > 0 ? 0 : -1);
    }

    @Override
    String addingText() {
        return "Adding a new book";
    }

    @Override
    String editingText(Book b) {
        return "Editing book " + b.isbn() + " - " + b.title();
    }

    @Override
    String removeText(Book b) {
        return "Remove \"" + b.title() + "\" (ISBN " + b.isbn() + ")?\nIt is hidden from the lists; old sales keep it.";
    }

    @Override
    void deactivate(int id) throws SQLException {
        store.deactivate(id);
    }

    @Override
    void save() {
        BookInput input;
        try {
            input = new BookDraft(isbn.getText(), title.getText(), author.getText(),
                    (Category) category.getSelectedItem(), year.getText(), price.getText(), stock.getText())
                    .validate();
        } catch (ValidationException e) {
            reject(e.field(), e.getMessage());
            return;
        }
        clearMessage();
        Integer id = editing == null ? null : editing.id();
        // An untouched stock field must not write stock back over a change made elsewhere.
        Integer expected = id == null || input.stock() == loadedStock ? null : loadedStock;
        run(() -> id == null ? store.add(input) : store.update(id, input, expected),
                saved -> load(saved, true), error -> saveFailed(error, input, id == null));
    }

    private void saveFailed(Throwable error, BookInput input, boolean adding) {
        if (error instanceof BookStore.RemovedIsbnException removed) {
            removedIsbn(removed, input, adding);
        } else if (error instanceof BookStore.StockChangedException changed) {
            stockChanged(changed.current(), input.stock());
        } else if (error instanceof BookStore.DuplicateIsbnException) {
            reject("isbn", error.getMessage());
        } else if (error instanceof RecordNotFoundException) {
            prompts.invalid(this, error.getMessage());
        } else {
            prompts.error(this, error);
        }
    }

    private void removedIsbn(BookStore.RemovedIsbnException removed, BookInput input, boolean adding) {
        if (!adding) {
            reject("isbn", "ISBN " + Ui.excerpt(input.isbn(), 20) + " belongs to a removed book ("
                    + Ui.excerpt(removed.title(), 40)
                    + "). Use another ISBN, or add a new book with it to restore that one.");
        } else if (prompts.confirm(this, "A removed book has this ISBN (" + removed.title()
                + "). Restore it with the values in the form?")) {
            run(() -> store.restore(input), saved -> load(saved, true));
        }
    }

    /** Shows the stock as it is now, keeps everything else typed, saves nothing. */
    private void stockChanged(int current, int typed) {
        loadedStock = current;
        stock.setText(String.valueOf(current));
        prompts.invalid(this, "The stock of this book changed to " + current + " since you opened it (you typed "
                + typed + "). Nothing was saved. Check the stock, then Save again.");
        reload();
    }
}
