package bookshop.model;

import java.math.BigDecimal;

/** A book as stored. */
public record Book(int id, String isbn, String title, String author, int categoryId, String categoryName,
        int publishYear, BigDecimal price, int stock) {
}
