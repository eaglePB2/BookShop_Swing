package bookshop.db;

import bookshop.model.ValidationException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;

/** The one rule for "a day": a local day on this PC, typed as dd/MM/yyyy, from its first moment to the next day's. */
public final class Days {

    /** From (included) up to the end (not included): whole local days. */
    public record Range(OffsetDateTime from, OffsetDateTime to) {
    }

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM/uuuu")
            .withResolverStyle(ResolverStyle.STRICT);

    private Days() {
    }

    /** The date typed as dd/MM/yyyy; otherwise a {@link ValidationException} for {@code field} with {@code message}. */
    public static LocalDate parse(String field, String text, String message) {
        try {
            return LocalDate.parse(text.strip(), DAY);
        } catch (DateTimeParseException e) {
            throw new ValidationException(field, message);
        }
    }

    public static LocalDate parseFrom(String text) {
        return parse("from", text, "From date: type it as dd/MM/yyyy, for example 31/12/2026.");
    }

    public static LocalDate parseTo(String text) {
        return parse("to", text, "To date: type it as dd/MM/yyyy, for example 31/12/2026.");
    }

    /** Both days included. A From after To is a {@link ValidationException} on "from". */
    public static Range range(LocalDate from, LocalDate to) {
        if (from.isAfter(to)) {
            throw new ValidationException("from", "From date must not be after To date.");
        }
        ZoneId zone = ZoneId.systemDefault();
        return new Range(from.atStartOfDay(zone).toOffsetDateTime(), to.plusDays(1).atStartOfDay(zone).toOffsetDateTime());
    }
}
