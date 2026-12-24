package bookshop.export;

import static bookshop.export.CsvFile.cell;
import static bookshop.export.CsvFile.money;

import bookshop.db.ReportStore.SaleLine;
import bookshop.model.Book;
import bookshop.model.Customer;
import java.math.BigDecimal;
import java.util.List;

/** The header and rows of each CSV. The first row of the result is the header. */
public final class CsvExport {

    /** Header and rows together; {@code rows} is empty when there is nothing to export. */
    public record Table(List<String> header, List<List<String>> rows) {
    }

    private CsvExport() {
    }

    public static Table books(List<Book> books) {
        return new Table(List.of("ISBN", "Title", "Author", "Category", "Year", "Price (RM)", "Stock"),
                books.stream().map(b -> List.of(cell(b.isbn()), cell(b.title()), cell(b.author()),
                        cell(b.categoryName()), String.valueOf(b.publishYear()), money(b.price()),
                        String.valueOf(b.stock()))).toList());
    }

    public static Table customers(List<Customer> customers) {
        return new Table(List.of("Customer ID", "Name", "Phone", "Notes"),
                customers.stream().map(c -> List.of(String.valueOf(c.id()), cell(c.name()),
                        CsvFile.phoneCell(c.phone()), cell(c.notes()))).toList());
    }

    public static Table sales(List<SaleLine> lines) {
        return new Table(List.of("Sale ID", "Date and time", "Customer ID", "Customer name", "ISBN", "Title",
                "Quantity", "Unit price (RM)", "Line total (RM)", "Status", "Staff"),
                lines.stream().map(l -> List.of(String.valueOf(l.saleId()), CsvFile.when(l.soldAt()),
                        String.valueOf(l.customerId()), cell(l.customerName()), cell(l.isbn()), cell(l.title()),
                        String.valueOf(l.quantity()), money(l.unitPrice()),
                        money(l.unitPrice().multiply(BigDecimal.valueOf(l.quantity()))),
                        l.voided() ? "Voided" : "Completed", cell(l.staffUsername()))).toList());
    }
}
