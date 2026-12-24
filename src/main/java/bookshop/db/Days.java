package bookshop.db;

import bookshop.model.ValidationException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.regex.Pattern;

/**
 * The one rule for "a day": a local day on this PC, from its first moment to the next day's. Typed day first as
 * d/M/yyyy: day and month of 1 or 2 digits, year of 4 digits. Shown by the app as dd/MM/yyyy.
 */
public final class Days {

    /** From (included) up to the end (not included): whole local days. */
    public record Range(OffsetDateTime from, OffsetDateTime to) {
    }

    private static final Pattern TYPED = Pattern.compile("\\d{1,2}/\\d{1,2}/\\d{4}");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d/M/uuuu")
            .withResolverStyle(ResolverStyle.STRICT);
    private static final DateTimeFormatter SHOWN = DateTimeFormatter.ofPattern("dd/MM/uuuu");

    private Days() {
    }

    /** A day as the app fills it in: dd/MM/yyyy. */
    public static String format(LocalDate day) {
        return SHOWN.format(day);
    }

    /** The date typed as d/M/yyyy (1 or 2 digit day and month, 4 digit year); otherwise a {@link ValidationException} for {@code field} with {@code message}. */
    public static LocalDate parse(String field, String text, String message) {
        String typed = text.strip();
        try {
            if (TYPED.matcher(typed).matches()) {
                return LocalDate.parse(typed, DAY);
            }
        } catch (DateTimeParseException e) {
            // falls through to the message
        }
        throw new ValidationException(field, message);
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
