package bookshop.db;

import bookshop.model.Book;
import bookshop.model.BookInput;
import bookshop.model.Category;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** Books. Removing one only hides it, so old sales keep their book. */
public final class BookStore {

    /** An active book already has this ISBN. */
    public static final class DuplicateIsbnException extends RuntimeException {
        DuplicateIsbnException(String isbn) {
            super("A book with ISBN " + isbn + " already exists.");
        }
    }

    /** A removed book has this ISBN; the caller may offer to restore it. */
    public static final class RemovedIsbnException extends RuntimeException {
        private final int bookId;
        private final String title;

        RemovedIsbnException(String isbn, int bookId, String title) {
            super("A removed book (" + title + ") already has ISBN " + isbn + ".");
            this.bookId = bookId;
            this.title = title;
        }

        public int bookId() {
            return bookId;
        }

        public String title() {
            return title;
        }
    }

    private static final String UNIQUE_VIOLATION = "23505";
    private static final String SELECT = "SELECT b.id, b.isbn, b.title, b.author, b.category_id, c.name, "
            + "b.publish_year, b.price, b.stock FROM book b JOIN category c ON c.id = b.category_id ";
    private static final String FIELDS = "isbn = ?, title = ?, author = ?, category_id = ?, "
            + "publish_year = ?, price = ?, stock = ?";

    private final Database database;

    public BookStore(Database database) {
        this.database = database;
    }

    public List<Category> categories() throws SQLException {
        try (Connection connection = database.open();
                PreparedStatement statement = connection.prepareStatement("SELECT id, name FROM category ORDER BY name");
                ResultSet result = statement.executeQuery()) {
            List<Category> found = new ArrayList<>();
            while (result.next()) {
                found.add(new Category(result.getInt(1), result.getString(2)));
            }
            return found;
        }
    }

    /** Active books whose ISBN, title or author contains the text, ignoring case. Blank lists all. */
    public List<Book> search(String text) throws SQLException {
        String sql = SELECT + "WHERE b.active AND (b.title ILIKE ? ESCAPE '\\' OR b.author ILIKE ? ESCAPE '\\' "
                + "OR b.isbn LIKE ? ESCAPE '\\') ORDER BY b.title, b.id";
        String like = Sql.contains(text);
        String digits = BookInput.stripIsbn(text);
        // A search of only dashes or spaces must not match every ISBN.
        String isbnLike = digits.isEmpty() ? like : Sql.contains(digits);
        try (Connection connection = database.open();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, like);
            statement.setString(2, like);
            statement.setString(3, isbnLike);
            try (ResultSet result = statement.executeQuery()) {
                List<Book> found = new ArrayList<>();
                while (result.next()) {
                    found.add(new Book(result.getInt(1), result.getString(2), result.getString(3),
                            result.getString(4), result.getInt(5), result.getString(6), result.getInt(7),
                            result.getBigDecimal(8), result.getInt(9)));
                }
                return found;
            }
        }
    }

    public int add(BookInput input) throws SQLException {
        String sql = "INSERT INTO book (isbn, title, author, category_id, publish_year, price, stock) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?) RETURNING id";
        return write(sql, input, null);
    }

    public int update(int id, BookInput input) throws SQLException {
        return write("UPDATE book SET " + FIELDS + " WHERE id = ? AND active RETURNING id", input, id);
    }

    /** Reactivates the removed book with this ISBN and overwrites it with the given values. */
    public int restore(BookInput input) throws SQLException {
        return write("UPDATE book SET " + FIELDS + ", active = true WHERE isbn = ? AND NOT active RETURNING id",
                input, input.isbn());
    }

    public void deactivate(int id) throws SQLException {
        try (Connection connection = database.open();
                PreparedStatement statement = connection.prepareStatement(
                        "UPDATE book SET active = false WHERE id = ? AND active")) {
            statement.setInt(1, id);
            if (statement.executeUpdate() == 0) {
                throw new RecordNotFoundException("book");
            }
        }
    }

    /** Runs a statement that takes the seven fields, then an optional key, and returns the row's id. */
    private int write(String sql, BookInput input, Object key) throws SQLException {
        try (Connection connection = database.open();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, input.isbn());
            statement.setString(2, input.title());
            statement.setString(3, input.author());
            statement.setInt(4, input.categoryId());
            statement.setInt(5, input.publishYear());
            statement.setBigDecimal(6, input.price());
            statement.setInt(7, input.stock());
            if (key != null) {
                statement.setObject(8, key);
            }
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    throw new RecordNotFoundException("book");
                }
                return result.getInt(1);
            }
        } catch (SQLException e) {
            RuntimeException duplicate = UNIQUE_VIOLATION.equals(e.getSQLState()) ? whoHas(input.isbn()) : null;
            if (duplicate != null) {
                throw duplicate;
            }
            throw e;
        }
    }

    /** Looks up the book that owns the ISBN after the constraint refused it; null if it vanished meanwhile. */
    private RuntimeException whoHas(String isbn) throws SQLException {
        try (Connection connection = database.open();
                PreparedStatement statement = connection.prepareStatement(
                        "SELECT id, title, active FROM book WHERE isbn = ?")) {
            statement.setString(1, isbn);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    return null;
                }
                return result.getBoolean(3) ? new DuplicateIsbnException(isbn)
                        : new RemovedIsbnException(isbn, result.getInt(1), result.getString(2));
            }
        }
    }
}
