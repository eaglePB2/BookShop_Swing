package bookshop.model;

import java.math.BigDecimal;

/** The book form exactly as typed. {@link #validate()} gives the checked values or says which field is wrong. */
public record BookDraft(String isbn, String title, String author, Category category,
        String year, String price, String stock) {

    private static final BigDecimal MAX_PRICE = new BigDecimal("99999999.99");

    public BookInput validate() {
        String digits = BookInput.stripIsbn(isbn);
        if (!digits.matches("\\d+")) {
            throw new ValidationException("isbn", "ISBN must contain digits only (dashes are fine).");
        }
        if (category == null) {
            throw new ValidationException("category", "Choose a category.");
        }
        return new BookInput(digits, required("title", "Title", title), required("author", "Author", author),
                category.id(), whole("year", year, 1, 9999), money(),
                stock.isBlank() ? 0 : whole("stock", stock, 0, Integer.MAX_VALUE));
    }

    private static String required(String field, String label, String text) {
        if (text.isBlank()) {
            throw new ValidationException(field, label + " is required.");
        }
        return text.strip();
    }

    /** The label in the message is the field name with a capital letter. */
    private static int whole(String field, String text, int min, int max) {
        String label = Character.toUpperCase(field.charAt(0)) + field.substring(1);
        try {
            int value = Integer.parseInt(text.strip());
            if (value >= min && value <= max) {
                return value;
            }
        } catch (NumberFormatException e) {
            // falls through to the message below
        }
        String range = max == Integer.MAX_VALUE ? min + " or more" : "from " + min + " to " + max;
        throw new ValidationException(field, label + " must be a whole number " + range + ".");
    }

    private BigDecimal money() {
        String text = price.strip();
        BigDecimal value;
        try {
            // BigDecimal accepts 1e1; a price is typed as plain digits.
            value = text.matches(".*[eE].*") ? null : new BigDecimal(text);
        } catch (NumberFormatException e) {
            value = null;
        }
        if (value == null) {
            throw new ValidationException("price", "Price must be a number such as 25.90.");
        }
        if (value.signum() < 0 || value.compareTo(MAX_PRICE) > 0) {
            throw new ValidationException("price", "Price must be between 0 and 99999999.99.");
        }
        if (value.stripTrailingZeros().scale() > 2) {
            throw new ValidationException("price", "Price can have at most 2 decimal places.");
        }
        return value.setScale(2);
    }
}
