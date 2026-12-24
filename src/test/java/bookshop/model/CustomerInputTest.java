package bookshop.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class CustomerInputTest {

    private static String phoneOf(String phone) {
        return new CustomerInput("Aiman Test", phone, "").phone();
    }

    @Test
    void anEmptyPhoneAndAStoredNumberAreAccepted() {
        assertEquals("", phoneOf(""));
        assertEquals("", phoneOf("  "));
        assertEquals("+60 123456789", phoneOf(" +60 123456789 "));
        for (Phone.Country c : Phone.COUNTRIES) {
            assertEquals("+" + c.code() + " 1234567", phoneOf("+" + c.code() + " 1234567"));
        }
        assertEquals("+673 123456789012", phoneOf("+673 123456789012"));
    }

    @Test
    void freeTextAnUnlistedCodeAndABadLengthAreRefused() {
        for (String bad : List.of("012-3456", "019", "call after 5", "0123456789", "+60123456789",
                "+99 123456789", "+6 1234567", "+60  123456789", "+60 123456", "+60 1234567890123456",
                "+673 1234567890123", "+1 123456789012345", "+60 12-345 6789", "60 123456789")) {
            ValidationException e = assertThrows(ValidationException.class, () -> phoneOf(bad), bad);
            assertEquals("phone", e.field(), bad);
            assertTrue(e.getMessage().startsWith("Phone:"), e.getMessage());
        }
    }

    @Test
    void theNameIsCheckedFirst() {
        assertEquals("name", assertThrows(ValidationException.class,
                () -> new CustomerInput(" ", "free text", "")).field());
    }
}
