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
}
