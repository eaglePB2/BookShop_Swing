package bookshop.db;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import bookshop.model.ValidationException;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;

class DaysTest {

    @Test
    void parsesValidAndLeapDays() {
        assertEquals(LocalDate.of(2026, 12, 31), Days.parseFrom(" 31/12/2026 "));
        assertEquals(LocalDate.of(2028, 2, 29), Days.parseTo("29/02/2028"));
    }

    @Test
    void rejectsBadTextNamingTheField() {
        for (String bad : new String[] {"29/02/2027", "2026-03-09", "", "abc", "1/1/2026"}) {
            ValidationException from = assertThrows(ValidationException.class, () -> Days.parseFrom(bad));
            assertEquals("from", from.field());
            assertEquals(true, from.getMessage().startsWith("From date"));
            assertEquals("to", assertThrows(ValidationException.class, () -> Days.parseTo(bad)).field());
        }
    }

    @Test
    void searchMessageIsKept() {
        ValidationException e = assertThrows(ValidationException.class,
                () -> Days.parse("search", "x", "Type the date as dd/MM/yyyy, for example 31/12/2026."));
        assertEquals("search", e.field());
    }

    @Test
    void rangeIncludesBothWholeDays() {
        LocalDate a = LocalDate.of(2026, 3, 9);
        Days.Range one = Days.range(a, a);
        assertEquals(a.atStartOfDay(ZoneId.systemDefault()).toOffsetDateTime(), one.from());
        assertEquals(a.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toOffsetDateTime(), one.to());
        Days.Range two = Days.range(a, a.plusDays(1));
        assertEquals(a.plusDays(2).atStartOfDay(ZoneId.systemDefault()).toOffsetDateTime(), two.to());
        // Days with a clock change are not 24 hours long; this day is not one.
        assertEquals(Duration.ofHours(24), Duration.between(
                Days.range(LocalDate.of(2026, 1, 15), LocalDate.of(2026, 1, 15)).from(),
                Days.range(LocalDate.of(2026, 1, 15), LocalDate.of(2026, 1, 15)).to()));
    }

    @Test
    void fromAfterToNamesFrom() {
        ValidationException e = assertThrows(ValidationException.class,
                () -> Days.range(LocalDate.of(2026, 3, 10), LocalDate.of(2026, 3, 9)));
        assertEquals("from", e.field());
        assertEquals(true, e.getMessage().startsWith("From date"));
    }
}
