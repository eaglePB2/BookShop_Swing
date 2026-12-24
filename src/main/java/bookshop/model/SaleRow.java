package bookshop.model;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.stream.Collectors;

/** A stored sale with its items. The total is always calculated from them. */
public record SaleRow(int id, int customerId, String customerName, OffsetDateTime soldAt, boolean voided,
        List<SaleItem> items) {

    public BigDecimal total() {
        return items.stream().map(i -> i.unitPrice().multiply(BigDecimal.valueOf(i.quantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** "Book A x2, Book B x1", in book ID order. */
    public String details() {
        return items.stream().map(i -> i.title() + " x" + i.quantity()).collect(Collectors.joining(", "));
    }
}
