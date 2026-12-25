package bookshop.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import bookshop.model.Book;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class NewSaleLinesTest {

    private static Book book(String price, int stock) {
        return new Book(1, "9780000000011", "Book A", "x", 1, "Fiction", 2001, new BigDecimal(price), stock);
    }

    @Test
    void aNewPriceOnAShortLineIsReportedAndFlaggedUntilTheQuantityIsEdited() {
        NewSaleLines lines = new NewSaleLines(() -> true);
        assertNull(lines.add(book("10.50", 5), 3));

        List<String> news = lines.refresh(List.of(book("11.00", 2)));

        assertEquals(List.of("Book A: only 2 left, price changed to RM 11.00."), news);
        assertEquals("only 2 left; price changed", lines.model.getValueAt(0, 5));
        assertNull(lines.setQuantity(1, "2"));
        assertEquals("price changed", lines.model.getValueAt(0, 5));
    }

    @Test
    void aQuantityOutsideOneToStockIsRefused() {
        NewSaleLines lines = new NewSaleLines(() -> true);
        lines.add(book("10.50", 5), 2);
        for (String bad : List.of("", " ", "x", "0", "-1", "1.5", "6", "1234567890")) {
            assertTrue(lines.setQuantity(1, bad).text().contains("1 to 5"), bad);
        }
        assertEquals(2, lines.model.getValueAt(0, 2));
        for (String bad : List.of("x", "0", "6")) {
            assertFalse(lines.setQuantity(1, bad).changedElsewhere(), bad + " is a typing mistake");
        }
    }

    @Test
    void aVanishedLineAndALineWithNoStockAreChangesMadeElsewhere() {
        NewSaleLines lines = new NewSaleLines(() -> true);
        lines.add(book("10.50", 5), 2);

        NewSaleLines.Refusal gone = lines.setQuantity(99, "1");
        assertTrue(gone.changedElsewhere());
        assertTrue(gone.text().contains("no longer on the sale"));

        lines.refresh(List.of(book("10.50", 0)));
        NewSaleLines.Refusal none = lines.setQuantity(1, "1");
        assertTrue(none.changedElsewhere());
        assertTrue(none.text().contains("no stock left"));
        assertEquals(2, lines.model.getValueAt(0, 2));
    }
}
