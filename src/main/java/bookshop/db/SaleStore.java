package bookshop.db;

import bookshop.model.SaleItem;
import bookshop.model.SaleLineInput;
import bookshop.model.SaleRow;
import bookshop.model.SaleSearch;
import bookshop.model.ValidationException;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Sales. Saving takes the stock and voiding gives it back, each in one transaction. */
public final class SaleStore {

    /** The sale cannot be made as asked; the message says which book or customer and why. */
    public static final class SaleRefusedException extends RuntimeException {
        SaleRefusedException(String message) {
            super(message);
        }
    }

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM/uuuu")
            .withResolverStyle(ResolverStyle.STRICT);

    /** The WHERE part of a search and its values, in order. */
    private record Filter(String where, List<Object> values) {
    }

    private final Database database;

    public SaleStore(Database database) {
        this.database = database;
    }

    /** Stores the sale and takes the stock, all or nothing. Returns the sale ID. */
    public int save(int customerId, int staffId, List<SaleLineInput> lines) throws SQLException {
        check(lines);
        List<SaleLineInput> ordered = lines.stream().sorted(Comparator.comparingInt(SaleLineInput::bookId)).toList();
        return database.inTransaction(connection -> {
            requireCustomer(connection, customerId);
            int saleId = insertSale(connection, customerId, staffId);
            for (SaleLineInput line : ordered) {
                takeStock(connection, line);
                insertItem(connection, saleId, line);
            }
            return saleId;
        });
    }

    private static void check(List<SaleLineInput> lines) {
        if (lines.isEmpty()) {
            throw new ValidationException("lines", "A sale needs at least one book.");
        }
        HashSet<Integer> seen = new HashSet<>();
        for (SaleLineInput line : lines) {
            if (line.quantity() < 1) {
                throw new ValidationException("quantity", "The quantity must be 1 or more.");
            }
            if (!seen.add(line.bookId())) {
                throw new ValidationException("lines", "The same book is on the sale twice.");
            }
        }
    }

    private static void requireCustomer(Connection connection, int customerId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT 1 FROM customer WHERE id = ? AND active FOR SHARE")) {
            statement.setInt(1, customerId);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    throw new SaleRefusedException("The customer was removed. Choose another customer.");
                }
            }
        }
    }

    private static int insertSale(Connection connection, int customerId, int staffId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO sale (customer_id, staff_id) VALUES (?, ?) RETURNING id")) {
            statement.setInt(1, customerId);
            statement.setInt(2, staffId);
            try (ResultSet result = statement.executeQuery()) {
                result.next();
                return result.getInt(1);
            }
        }
    }

    /** One conditional UPDATE: it succeeds only if the book is active, in stock and still at the shown price. */
    private static void takeStock(Connection connection, SaleLineInput line) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "UPDATE book SET stock = stock - ? WHERE id = ? AND active AND stock >= ? AND price = ?")) {
            statement.setInt(1, line.quantity());
            statement.setInt(2, line.bookId());
            statement.setInt(3, line.quantity());
            statement.setBigDecimal(4, line.price());
            if (statement.executeUpdate() == 0) {
                throw refusal(connection, line);
            }
        }
    }

    private static SaleRefusedException refusal(Connection connection, SaleLineInput line) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT title, isbn, active, stock, price FROM book WHERE id = ?")) {
            statement.setInt(1, line.bookId());
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    return new SaleRefusedException("Book " + line.bookId() + " was not found.");
                }
                String name = "\"" + result.getString(1) + "\" (ISBN " + result.getString(2) + ") ";
                if (!result.getBoolean(3)) {
                    return new SaleRefusedException(name + "has been removed.");
                }
                BigDecimal price = result.getBigDecimal(5);
                if (price.compareTo(line.price()) != 0) {
                    return new SaleRefusedException(name + "price changed to RM " + price.toPlainString() + ".");
                }
                return new SaleRefusedException(name + "has only " + result.getInt(4) + " left.");
            }
        }
    }

    private static void insertItem(Connection connection, int saleId, SaleLineInput line) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO sale_item (sale_id, book_id, quantity, unit_price) VALUES (?, ?, ?, ?)")) {
            statement.setInt(1, saleId);
            statement.setInt(2, line.bookId());
            statement.setInt(3, line.quantity());
            statement.setBigDecimal(4, line.price());
            statement.executeUpdate();
        }
    }

    /** Voids the sale and returns its stock. False if it was already voided (nothing changes). */
    public boolean voidSale(int saleId) throws SQLException {
        return database.inTransaction(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(
                    "UPDATE sale SET voided_at = now() WHERE id = ? AND voided_at IS NULL")) {
                statement.setInt(1, saleId);
                if (statement.executeUpdate() == 0) {
                    requireSale(connection, saleId);
                    return false;
                }
            }
            giveBack(connection, saleId);
            return true;
        });
    }

    private static void requireSale(Connection connection, int saleId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT 1 FROM sale WHERE id = ?")) {
            statement.setInt(1, saleId);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    throw new RecordNotFoundException("sale");
                }
            }
        }
    }

    /** Book by book in ID order, like {@link #save}, so two transactions never wait on each other in a circle. */
    private static void giveBack(Connection connection, int saleId) throws SQLException {
        Map<Integer, Integer> quantities = new LinkedHashMap<>();
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT book_id, quantity FROM sale_item WHERE sale_id = ? ORDER BY book_id")) {
            statement.setInt(1, saleId);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    quantities.put(result.getInt(1), result.getInt(2));
                }
            }
        }
        for (Map.Entry<Integer, Integer> item : quantities.entrySet()) {
            try (PreparedStatement statement = connection.prepareStatement(
                    "UPDATE book SET stock = stock + ? WHERE id = ?")) {
                statement.setInt(1, item.getValue());
                statement.setInt(2, item.getKey());
                statement.executeUpdate();
            }
        }
    }

    /** Sales matching the search, newest first, voided ones and removed customers and books included. */
    public List<SaleRow> search(SaleSearch search) throws SQLException {
        Filter filter = filter(search);
        String sql = "SELECT s.id, s.customer_id, c.name, s.sold_at, s.voided_at IS NOT NULL, "
                + "i.book_id, b.isbn, b.title, i.quantity, i.unit_price FROM sale s "
                + "JOIN customer c ON c.id = s.customer_id JOIN sale_item i ON i.sale_id = s.id "
                + "JOIN book b ON b.id = i.book_id WHERE " + filter.where()
                + " ORDER BY s.sold_at DESC, s.id DESC, i.book_id";
        try (Connection connection = database.open();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int i = 0; i < filter.values().size(); i++) {
                statement.setObject(i + 1, filter.values().get(i));
            }
            try (ResultSet result = statement.executeQuery()) {
                return group(result);
            }
        }
    }

    /** One row per item, sorted by sale: gathers the items of each sale. */
    private static List<SaleRow> group(ResultSet result) throws SQLException {
        Map<Integer, SaleRow> sales = new LinkedHashMap<>();
        while (result.next()) {
            SaleRow sale = sales.get(result.getInt(1));
            if (sale == null) {
                sale = new SaleRow(result.getInt(1), result.getInt(2), result.getString(3),
                        result.getObject(4, OffsetDateTime.class), result.getBoolean(5), new ArrayList<>());
                sales.put(sale.id(), sale);
            }
            sale.items().add(new SaleItem(result.getInt(6), result.getString(7), result.getString(8),
                    result.getInt(9), result.getBigDecimal(10)));
        }
        return List.copyOf(sales.values());
    }

    private static Filter filter(SaleSearch search) {
        String text = search.text().strip();
        if (text.isEmpty()) {
            return new Filter("TRUE", List.of());
        }
        return switch (search.kind()) {
            case NAME -> new Filter("c.name ILIKE ? ESCAPE '\\'", List.of(Sql.contains(text)));
            case CUSTOMER_ID -> new Filter("s.customer_id = ?", List.of(customerId(text)));
            case DATE -> day(text);
        };
    }

    private static int customerId(String text) {
        if (!text.matches("\\d{1,9}")) {
            throw new ValidationException("search", "A customer ID is a whole number, for example 12.");
        }
        return Integer.parseInt(text);
    }

    /** The local day on this PC: from its first moment up to, not including, the next day's. */
    private static Filter day(String text) {
        LocalDate date;
        try {
            date = LocalDate.parse(text, DAY);
        } catch (DateTimeParseException e) {
            throw new ValidationException("search", "Type the date as dd/MM/yyyy, for example 31/12/2026.");
        }
        ZoneId zone = ZoneId.systemDefault();
        return new Filter("s.sold_at >= ? AND s.sold_at < ?", List.of(
                date.atStartOfDay(zone).toOffsetDateTime(), date.plusDays(1).atStartOfDay(zone).toOffsetDateTime()));
    }
}
