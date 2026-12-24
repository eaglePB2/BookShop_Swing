package bookshop.db;

import bookshop.model.Customer;
import bookshop.model.CustomerInput;
import bookshop.model.Phone;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** Customers. Removing one only hides it, so old sales keep their customer. */
public final class CustomerStore {

    private final Database database;

    public CustomerStore(Database database) {
        this.database = database;
    }

    /** A stored number as {@link Phone} defines it, so the two cannot drift apart. */
    private static final String STORED = "phone ~ '^(" + Phone.storedRegex() + ")$'";
    /** The number without its country code; an old free-text value as it is. */
    private static final String NUMBER = "(CASE WHEN " + STORED + " THEN split_part(phone, ' ', 2) ELSE phone END)";
    private static final String DIGITS = "regexp_replace(phone, '[^0-9]', '', 'g')";

    /**
     * Active customers whose name or phone contains the text, or whose ID equals it. Blank lists all. A text
     * that is a number also finds a stored number however it is typed (see {@link Phone#searchKey}).
     */
    public List<Customer> search(String text) throws SQLException {
        String sql = "SELECT id, name, phone, notes FROM customer WHERE active AND "
                + "(name ILIKE ? ESCAPE '\\' OR " + NUMBER + " ILIKE ? ESCAPE '\\' OR id = ? OR "
                + "(? AND phone LIKE ? AND regexp_replace(" + NUMBER + ", '[^0-9]', '', 'g') LIKE ?) OR "
                + "(? AND " + STORED + " AND " + DIGITS + " LIKE ?)) ORDER BY id";
        String like = Sql.contains(text);
        String trimmed = text.strip();
        int id = trimmed.matches("\\d{1,9}") ? Integer.parseInt(trimmed) : -1;
        Phone.Key key = Phone.searchKey(text);
        try (Connection connection = database.open();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, like);
            statement.setString(2, like);
            statement.setInt(3, id);
            statement.setBoolean(4, key.active());
            statement.setString(5, key.prefix() == null ? "%" : key.prefix() + "%");
            statement.setString(6, "%" + key.digits() + "%");
            statement.setBoolean(7, key.whole() != null);
            statement.setString(8, key.whole() == null ? "" : key.whole() + "%");
            return read(statement);
        }
    }

    private static List<Customer> read(PreparedStatement statement) throws SQLException {
        try (ResultSet result = statement.executeQuery()) {
            List<Customer> found = new ArrayList<>();
            while (result.next()) {
                found.add(new Customer(result.getInt(1), result.getString(2),
                        result.getString(3), result.getString(4)));
            }
            return found;
        }
    }

    public int add(CustomerInput input) throws SQLException {
        String sql = "INSERT INTO customer (name, phone, notes) VALUES (?, ?, ?) RETURNING id";
        try (Connection connection = database.open();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            bind(statement, input);
            try (ResultSet result = statement.executeQuery()) {
                result.next();
                return result.getInt(1);
            }
        }
    }

    public int update(int id, CustomerInput input) throws SQLException {
        String sql = "UPDATE customer SET name = ?, phone = ?, notes = ? WHERE id = ? AND active";
        return change(sql, id, input);
    }

    public void deactivate(int id) throws SQLException {
        change("UPDATE customer SET active = false WHERE id = ? AND active", id, null);
    }

    /** Runs an UPDATE whose last parameter is the ID; fails if no active row has it. */
    private int change(String sql, int id, CustomerInput input) throws SQLException {
        try (Connection connection = database.open();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            if (input != null) {
                bind(statement, input);
            }
            statement.setInt(input == null ? 1 : 4, id);
            if (statement.executeUpdate() == 0) {
                throw new RecordNotFoundException("customer");
            }
            return id;
        }
    }

    private static void bind(PreparedStatement statement, CustomerInput input) throws SQLException {
        statement.setString(1, input.name());
        statement.setString(2, input.phone());
        statement.setString(3, input.notes());
    }
}
