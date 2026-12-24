package bookshop.db;

import bookshop.model.Staff;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

/** Staff accounts and login. */
public final class StaffStore {

    /** Checked when the username is unknown, so both failures take the same time. */
    private static final String NO_USER_HASH = Passwords.hash(new char[0]);

    private final Database database;

    public StaffStore(Database database) {
        this.database = database;
    }

    public boolean hasStaff() throws SQLException {
        try (Connection connection = database.open();
                PreparedStatement statement = connection.prepareStatement("SELECT EXISTS (SELECT 1 FROM staff)");
                ResultSet result = statement.executeQuery()) {
            result.next();
            return result.getBoolean(1);
        }
    }

    /** Creates the first account. Fails if any account already exists. */
    public Staff createFirst(String username, char[] password) throws SQLException {
        if (username.isBlank() || password.length == 0) {
            throw new IllegalArgumentException("Username and password are required.");
        }
        String sql = "INSERT INTO staff (username, password_hash) "
                + "SELECT ?, ? WHERE NOT EXISTS (SELECT 1 FROM staff) RETURNING id";
        try (Connection connection = database.open();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, username.strip());
            statement.setString(2, Passwords.hash(password));
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    throw new IllegalStateException("A staff account already exists.");
                }
                return new Staff(result.getInt(1), username.strip());
            }
        }
    }

    /** Empty when the username or the password is wrong; callers must not say which. */
    public Optional<Staff> login(String username, char[] password) throws SQLException {
        String sql = "SELECT id, username, password_hash FROM staff WHERE username = ?";
        try (Connection connection = database.open();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, username.strip());
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    Passwords.matches(password, NO_USER_HASH);
                    return Optional.empty();
                }
                Staff staff = new Staff(result.getInt(1), result.getString(2));
                return Passwords.matches(password, result.getString(3)) ? Optional.of(staff) : Optional.empty();
            }
        }
    }
}
