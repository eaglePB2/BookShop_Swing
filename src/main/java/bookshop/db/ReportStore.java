package bookshop.db;

import bookshop.model.ValidationException;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

/** Read-only report queries. Removed books and customers still count in past sales. */
public final class ReportStore {

    /** Sales that were not voided, in whole local days. */
    public record Totals(int sales, long books, BigDecimal amount) {
    }

    public record LowStockRow(String isbn, String title, String author, String category, int stock) {
    }

    /** One book on one sale, for the sales CSV. */
    public record SaleLine(int saleId, OffsetDateTime soldAt, int customerId, String customerName, String isbn,
            String title, int quantity, BigDecimal unitPrice, boolean voided, String staffUsername) {
    }

    private static final String LIMIT_MESSAGE = "The limit must be a whole number, 0 or more.";

    private final Database database;

    public ReportStore(Database database) {
        this.database = database;
    }

    public Totals totals(LocalDate from, LocalDate to) throws SQLException {
        Days.Range range = Days.range(from, to);
        String sql = "SELECT count(DISTINCT s.id), COALESCE(sum(i.quantity), 0), "
                + "COALESCE(sum(i.quantity * i.unit_price), 0) FROM sale s JOIN sale_item i ON i.sale_id = s.id "
                + "WHERE s.voided_at IS NULL AND s.sold_at >= ? AND s.sold_at < ?";
        try (Connection connection = database.open();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setObject(1, range.from());
            statement.setObject(2, range.to());
            try (ResultSet result = statement.executeQuery()) {
                result.next();
                return new Totals(result.getInt(1), result.getLong(2), result.getBigDecimal(3).setScale(2));
            }
        }
    }

    /** Whole number, 0 or more, at most 9 digits; otherwise a {@link ValidationException} on "limit". */
    public static int parseLimit(String text) {
        String plain = text.strip();
        if (!plain.matches("\\d{1,9}")) {
            throw new ValidationException("limit", LIMIT_MESSAGE);
        }
        return Integer.parseInt(plain);
    }

    /** Active books with stock at or below the limit, lowest stock first. */
    public List<LowStockRow> lowStock(int limit) throws SQLException {
        if (limit < 0) {
            throw new ValidationException("limit", LIMIT_MESSAGE);
        }
        String sql = "SELECT b.isbn, b.title, b.author, c.name, b.stock FROM book b "
                + "JOIN category c ON c.id = b.category_id WHERE b.active AND b.stock <= ? "
                + "ORDER BY b.stock, b.title, b.id";
        try (Connection connection = database.open();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, limit);
            try (ResultSet result = statement.executeQuery()) {
                List<LowStockRow> rows = new ArrayList<>();
                while (result.next()) {
                    rows.add(new LowStockRow(result.getString(1), result.getString(2), result.getString(3),
                            result.getString(4), result.getInt(5)));
                }
                return rows;
            }
        }
    }

    /** One row per book sold, voided sales and removed customers and books included. */
    public List<SaleLine> saleLines(LocalDate from, LocalDate to) throws SQLException {
        Days.Range range = Days.range(from, to);
        String sql = "SELECT s.id, s.sold_at, s.customer_id, c.name, b.isbn, b.title, i.quantity, i.unit_price, "
                + "s.voided_at IS NOT NULL, COALESCE(u.username, '') FROM sale s "
                + "JOIN customer c ON c.id = s.customer_id JOIN sale_item i ON i.sale_id = s.id "
                + "JOIN book b ON b.id = i.book_id LEFT JOIN staff u ON u.id = s.staff_id "
                + "WHERE s.sold_at >= ? AND s.sold_at < ? ORDER BY s.sold_at, s.id, i.book_id";
        try (Connection connection = database.open();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setObject(1, range.from());
            statement.setObject(2, range.to());
            try (ResultSet result = statement.executeQuery()) {
                List<SaleLine> rows = new ArrayList<>();
                while (result.next()) {
                    rows.add(new SaleLine(result.getInt(1), result.getObject(2, OffsetDateTime.class),
                            result.getInt(3), result.getString(4), result.getString(5), result.getString(6),
                            result.getInt(7), result.getBigDecimal(8), result.getBoolean(9), result.getString(10)));
                }
                return rows;
            }
        }
    }
}
