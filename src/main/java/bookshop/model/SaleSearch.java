package bookshop.model;

/** What the Sales tab searches for. Blank text lists every sale, whatever the kind. */
public record SaleSearch(Kind kind, String text) {

    public enum Kind { NAME, CUSTOMER_ID, DATE }

    public static SaleSearch all() {
        return new SaleSearch(Kind.NAME, "");
    }
}
