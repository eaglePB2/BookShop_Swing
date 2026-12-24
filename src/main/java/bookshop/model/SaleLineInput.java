package bookshop.model;

import java.math.BigDecimal;

/** One book on a sale being saved. {@code price} is the price the user was shown. */
public record SaleLineInput(int bookId, int quantity, BigDecimal price) {
}
