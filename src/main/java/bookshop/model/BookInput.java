package bookshop.model;

import java.math.BigDecimal;

/** Checked values for adding or changing a book; get one from {@link BookDraft#validate()}. */
public record BookInput(String isbn, String title, String author, int categoryId, int publishYear,
        BigDecimal price, int stock) {

    /** Dashes and spaces are allowed when typing an ISBN but never stored. */
    public static String stripIsbn(String text) {
        return text.replaceAll("[-\\s]", "");
    }
}
