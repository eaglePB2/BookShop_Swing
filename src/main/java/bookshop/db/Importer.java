package bookshop.db;

import bookshop.model.ImportReport;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Loads the bundled categories and sample books into an empty database. */
public final class Importer {

    private static final Pattern BOOK_LINE = Pattern.compile(
            "(\\d+) \\| ([^|]+) \\| ([^|]+) \\| ([^|]+) \\| (\\d{4}) \\| RM (\\d{1,8}\\.\\d{2})");

    private final Connection connection;
    private final List<String> problems = new ArrayList<>();
    private final Map<String, Integer> categoryIds = new HashMap<>();
    private final Set<String> isbns = new HashSet<>();

    private Importer(Connection connection) {
        this.connection = connection;
    }

    /** Imports the bundled files. Does nothing unless the database has no categories and no books. */
    public static ImportReport importIfEmpty(Database database) throws SQLException {
        return importIfEmpty(database,
                Resources.text("/data/categories.txt"), Resources.text("/data/records.txt"));
    }

    static ImportReport importIfEmpty(Database database, String categories, String books) throws SQLException {
        return database.inTransaction(connection -> {
            Importer importer = new Importer(connection);
            if (!importer.isEmpty()) {
                return new ImportReport(0, 0, List.of());
            }
            importer.addCategories(lines(categories));
            importer.addBooks(lines(books));
            return new ImportReport(importer.categoryIds.size(), importer.isbns.size(),
                    List.copyOf(importer.problems));
        });
    }

    private static List<String> lines(String text) {
        return text.replace("\uFEFF", "").lines().toList();
    }

    private boolean isEmpty() throws SQLException {
        String sql = "SELECT NOT EXISTS (SELECT 1 FROM category) AND NOT EXISTS (SELECT 1 FROM book)";
        try (PreparedStatement statement = connection.prepareStatement(sql);
                ResultSet result = statement.executeQuery()) {
            result.next();
            return result.getBoolean(1);
        }
    }

    private void addCategories(List<String> lines) throws SQLException {
        for (int i = 0; i < lines.size(); i++) {
            String name = lines.get(i).strip();
            if (name.isEmpty()) {
                continue;
            }
            if (categoryIds.containsKey(name)) {
                reject("categories.txt", i, "duplicate category", name);
                continue;
            }
            categoryIds.put(name, insertCategory(name));
        }
    }

    private int insertCategory(String name) throws SQLException {
        String sql = "INSERT INTO category (name) VALUES (?) RETURNING id";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, name);
            try (ResultSet result = statement.executeQuery()) {
                result.next();
                return result.getInt(1);
            }
        }
    }

    private void addBooks(List<String> lines) throws SQLException {
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i).strip();
            if (line.isEmpty()) {
                continue;
            }
            Matcher fields = BOOK_LINE.matcher(line);
            String problem = problemWith(fields);
            if (problem != null) {
                reject("records.txt", i, problem, line);
                continue;
            }
            insertBook(fields);
            isbns.add(fields.group(1));
        }
    }

    /** Returns why the line cannot be imported, or null if it can. */
    private String problemWith(Matcher fields) {
        if (!fields.matches() || fields.group(2).isBlank() || fields.group(3).isBlank()) {
            return "not in the form ISBN | title | author | category | year | RM 0.00";
        }
        if (!categoryIds.containsKey(fields.group(4).strip())) {
            return "unknown category";
        }
        if (Integer.parseInt(fields.group(5)) == 0) {
            return "invalid year";
        }
        return isbns.contains(fields.group(1)) ? "duplicate ISBN" : null;
    }

    private void insertBook(Matcher fields) throws SQLException {
        String sql = "INSERT INTO book (isbn, title, author, category_id, publish_year, price, stock) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, fields.group(1));
            statement.setString(2, fields.group(2).strip());
            statement.setString(3, fields.group(3).strip());
            statement.setInt(4, categoryIds.get(fields.group(4).strip()));
            statement.setInt(5, Integer.parseInt(fields.group(5)));
            statement.setBigDecimal(6, new BigDecimal(fields.group(6)));
            statement.setInt(7, ThreadLocalRandom.current().nextInt(5, 51));
            statement.executeUpdate();
        }
    }

    private void reject(String file, int index, String reason, String line) {
        problems.add(file + " line " + (index + 1) + ": " + reason + ": " + line);
    }
}
