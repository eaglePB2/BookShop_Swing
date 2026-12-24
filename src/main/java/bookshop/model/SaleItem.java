package bookshop.model;

import java.math.BigDecimal;

/** A book on a stored sale, at the price it was sold for. */
public record SaleItem(int bookId, String isbn, String title, int quantity, BigDecimal unitPrice) {
}
