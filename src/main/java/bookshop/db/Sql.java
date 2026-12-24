package bookshop.db;

/** Small helpers shared by the stores. */
final class Sql {

    private Sql() {
    }

    /** A LIKE pattern matching text that contains {@code text}; use with {@code ESCAPE '\'}. */
    static String contains(String text) {
        String plain = text.strip().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        return "%" + plain + "%";
    }
}
