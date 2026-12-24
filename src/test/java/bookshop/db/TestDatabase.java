package bookshop.db;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/** The throwaway database from compose.test.yaml. The address is fixed so tests cannot reach the demo one. */
public final class TestDatabase {

    private TestDatabase() {
    }

    /** An empty database with the schema applied. */
    public static Database fresh() throws SQLException {
        Database database = new Database(new Settings(
                "jdbc:postgresql://127.0.0.1:5541/bookshop_test", "bookshop_test", "bookshop_test"));
        execute(database, "DROP SCHEMA public CASCADE");
        execute(database, "CREATE SCHEMA public");
        database.applySchema();
        return database;
    }

    public static void execute(Database database, String sql) throws SQLException {
        try (Connection connection = database.open();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.execute();
        }
    }

    public static String query(Database database, String sql) throws SQLException {
        try (Connection connection = database.open();
                PreparedStatement statement = connection.prepareStatement(sql);
                ResultSet result = statement.executeQuery()) {
            result.next();
            return result.getString(1);
        }
    }

    /** Adds a customer exactly as given, even with a phone that {@code CustomerInput} refuses (an old value). */
    public static int insertCustomer(Database database, String name, String phone, String notes) throws SQLException {
        try (Connection connection = database.open();
                PreparedStatement statement = connection.prepareStatement(
                        "INSERT INTO customer (name, phone, notes) VALUES (?, ?, ?) RETURNING id")) {
            statement.setString(1, name);
            statement.setString(2, phone);
            statement.setString(3, notes);
            try (ResultSet result = statement.executeQuery()) {
                result.next();
                return result.getInt(1);
            }
        }
    }
}
