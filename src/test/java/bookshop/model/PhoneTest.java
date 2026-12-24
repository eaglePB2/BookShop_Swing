package bookshop.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class PhoneTest {

    private static Phone.Country country(String code) {
        return Phone.COUNTRIES.stream().filter(c -> c.code().equals(code)).findFirst().orElseThrow();
    }

    @Test
    void theListIsInTheAgreedOrderAndShownWithItsCode() {
        assertEquals("Malaysia (+60), Singapore (+65), Brunei (+673), Indonesia (+62), Thailand (+66), "
                + "Philippines (+63), Vietnam (+84), China (+86), Hong Kong (+852), Taiwan (+886), Japan (+81), "
                + "South Korea (+82), India (+91), Australia (+61), New Zealand (+64), United Kingdom (+44), "
                + "US/Canada (+1)",
                Phone.COUNTRIES.stream().map(Phone.Country::toString).collect(Collectors.joining(", ")));
        assertEquals("60", Phone.DEFAULT.code());
    }

    @Test
    void everyCountryStoresAndSplitsBack() {
        for (Phone.Country c : Phone.COUNTRIES) {
            String stored = Phone.store(c, "123456789");
            assertEquals("+" + c.code() + " 123456789", stored);
            assertEquals(new Phone.Split(c, "123456789"), Phone.parse(stored).orElseThrow(), c.name());
            assertFalse(Phone.isOld(stored));
        }
    }

    @Test
    void codesThatStartAlikeNeverMixUp() {
        for (String code : List.of("60", "62", "63", "65", "66", "673")) {
            Phone.Country c = country(code);
            Phone.Split split = Phone.parse("+" + code + " 612345678").orElseThrow();
            assertEquals(c, split.country());
            assertEquals("612345678", split.number());
            assertEquals(new Phone.Split(c, "612345678"), Phone.fromPasted("+" + code + "612345678"));
            assertEquals(new Phone.Split(c, "612345678"), Phone.fromPasted("+" + code + " 61-234 5678"));
        }
    }

    @Test
    void oneLeadingZeroIsDropped() {
        assertEquals("+60 123456789", Phone.store(Phone.DEFAULT, "0123456789"));
        assertEquals("+60 123456789", Phone.store(Phone.DEFAULT, "012-345 6789"));
        assertEquals("+60 0123456", Phone.store(Phone.DEFAULT, "00123456"));
        assertEquals(new Phone.Split(Phone.DEFAULT, "123456789"), Phone.fromPasted("+60 0123456789"));
    }

    @Test
    void emptyIsAllowed() {
        assertEquals("", Phone.store(Phone.DEFAULT, ""));
        assertEquals("", Phone.store(Phone.DEFAULT, " - "));
        assertFalse(Phone.isOld(""));
        assertTrue(Phone.parse("").isEmpty());
    }

    @Test
    void theLengthLimitsAreSevenAfterTheCodeAndFifteenWithIt() {
        assertEquals("+60 1234567", Phone.store(Phone.DEFAULT, "1234567"));
        assertEquals("+60 1234567", Phone.store(Phone.DEFAULT, "01234567"));
        assertEquals("phone", assertThrows(ValidationException.class,
                () -> Phone.store(Phone.DEFAULT, "123456")).field());
        assertThrows(ValidationException.class, () -> Phone.store(Phone.DEFAULT, "0123456"));
        assertThrows(ValidationException.class, () -> Phone.store(Phone.DEFAULT, "0"));

        assertEquals("+60 1234567890123", Phone.store(Phone.DEFAULT, "1234567890123"));
        assertThrows(ValidationException.class, () -> Phone.store(Phone.DEFAULT, "12345678901234"));
        assertEquals("+673 123456789012", Phone.store(country("673"), "123456789012"));
        assertThrows(ValidationException.class, () -> Phone.store(country("673"), "1234567890123"));
        assertEquals("+1 12345678901234", Phone.store(country("1"), "12345678901234"));
        assertThrows(ValidationException.class, () -> Phone.store(country("1"), "123456789012345"));
    }

    @Test
    void theMessageNamesTheFieldAndTheLimits() {
        String message = assertThrows(ValidationException.class, () -> Phone.store(Phone.DEFAULT, "12")).getMessage();
        assertTrue(message.startsWith("Phone:"), message);
        assertTrue(message.contains("7 to 13"), message);
        assertTrue(message.contains("+60"), message);
    }

    @Test
    void anUnlistedPastedCodeIsRefused() {
        ValidationException e = assertThrows(ValidationException.class, () -> Phone.fromPasted("+99 123456789"));
        assertEquals("phone", e.field());
        assertTrue(e.getMessage().contains("+99 123456789"), e.getMessage());
    }

    @Test
    void oldFreeTextIsNotAStoredNumber() {
        for (String old : List.of("012-3456", "019", "+60123456789", "+99 123456789", "+60 12-34", "call after 5",
                "+60 123456", "+60 1234567890123456", "+673 1234567890123")) {
            assertTrue(Phone.isOld(old), old);
            assertTrue(Phone.parse(old).isEmpty(), old);
        }
    }

    @Test
    void searchKeysForEveryWayOfTypingANumber() {
        assertEquals(new Phone.Key(null, "123456789"), Phone.searchKey("012-345 6789"));
        assertEquals(new Phone.Key("+60 ", "123456789"), Phone.searchKey("+60 12-345 6789"));
        // "1" is the code of US/Canada, so these digits also name the start of a +1 number.
        assertEquals(new Phone.Key(null, "123456789", "123456789"), Phone.searchKey("123456789"));
        assertEquals(new Phone.Key(null, "3456"), Phone.searchKey(" 3456 "));
        assertEquals(new Phone.Key("+60 ", ""), Phone.searchKey("+60"));
    }

    @Test
    void textThatCannotMatchEveryoneIsNoNumberSearch() {
        for (String text : List.of("0", "-", "", "  ", "00", "+", "+99 123", "aiman 012", "a1")) {
            Phone.Key key = Phone.searchKey(text);
            assertNull(key.prefix(), text);
            if (!text.equals("00")) {
                assertEquals("", key.digits(), text);
                assertFalse(key.active(), text);
            }
        }
        assertEquals("0", Phone.searchKey("00").digits());
    }

    @Test
    void sevenDigitsStartingWithACodeAlsoNameTheStartOfAWholeNumber() {
        assertEquals("60123456789", Phone.searchKey("60123456789").whole());
        assertEquals("60123456789", Phone.searchKey("60 12-345 6789").whole());
        assertEquals("60123456789", Phone.searchKey("600123456789").whole());
        assertEquals("6012345", Phone.searchKey("6012345").whole());
        assertEquals("6591234567", Phone.searchKey("65 9123 4567").whole());
        assertEquals("673234567", Phone.searchKey("673234567").whole());
        for (String text : List.of("60", "6", "1", "601234", "0123456789", "5551234567", "+60123456789")) {
            assertNull(Phone.searchKey(text).whole(), text);
        }
    }

    @Test
    void storedNumbersAreWhatTheListAndTheLimitsSay() {
        assertTrue(Phone.parse("+60 1234567").isPresent());
        assertTrue(Phone.parse("+60 0123456").isPresent());
        assertTrue(Phone.parse("+60 123456").isEmpty());
        assertTrue(Phone.parse("+60 1234567890123").isPresent());
        assertTrue(Phone.parse("+60 12345678901234").isEmpty());
        assertTrue(Phone.parse("+1 12345678901234").isPresent());
        assertTrue(Phone.parse("+1 123456789012345").isEmpty());
        assertTrue(Phone.parse("+99 1234567").isEmpty());
    }
}
