package bookshop.model;

import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Customer phone numbers. Stored as {@code +60 123456789}: a listed country code, one space, the number
 * without its leading 0. Anything else in the column is an old free-text value and is never rewritten.
 */
public final class Phone {

    /** A country in the picker. */
    public record Country(String name, String code) {

        @Override
        public String toString() {
            return name + " (+" + code + ")";
        }
    }

    /** A stored number split into its parts. */
    public record Split(Country country, String number) {
    }

    /**
     * What a search text means as a number: only stored numbers starting with {@code prefix} (null: any), whose
     * digits contain {@code digits}; and, when {@code whole} is not null, also stored numbers whose code and
     * number digits start with it. Blank digits and no prefix mean the text is not a number search.
     */
    public record Key(String prefix, String digits, String whole) {

        Key(String prefix, String digits) {
            this(prefix, digits, null);
        }

        public boolean active() {
            return !digits.isEmpty() || prefix != null;
        }
    }

    /** The list shown to the user, in this order. The codes have no common prefix, so a number picks one. */
    public static final List<Country> COUNTRIES = List.of(
            new Country("Malaysia", "60"), new Country("Singapore", "65"), new Country("Brunei", "673"),
            new Country("Indonesia", "62"), new Country("Thailand", "66"), new Country("Philippines", "63"),
            new Country("Vietnam", "84"), new Country("China", "86"), new Country("Hong Kong", "852"),
            new Country("Taiwan", "886"), new Country("Japan", "81"), new Country("South Korea", "82"),
            new Country("India", "91"), new Country("Australia", "61"), new Country("New Zealand", "64"),
            new Country("United Kingdom", "44"), new Country("US/Canada", "1"));

    public static final Country DEFAULT = COUNTRIES.get(0);

    private static final int MIN_NUMBER = 7;
    private static final int MAX_TOTAL = 15;
    private static final Pattern STORED = Pattern.compile(storedRegex());
    /** Searches with fewer digits than this never match from the start of code plus number. */
    private static final int WHOLE_MIN_DIGITS = 7;

    private Phone() {
    }

    /** What the stored form is, from the list: a listed code, one space, 7 digits up to 15 with the code. */
    public static String storedRegex() {
        return COUNTRIES.stream().map(c -> "\\+(" + c.code() + ") [0-9]{" + MIN_NUMBER + ","
                + (MAX_TOTAL - c.code().length()) + "}").collect(Collectors.joining("|"));
    }

    /** The digits of the text, nothing else. */
    public static String digits(String text) {
        return text.replaceAll("\\D", "");
    }

    private static String withoutLeadingZero(String digits) {
        return digits.startsWith("0") ? digits.substring(1) : digits;
    }

    /** The listed country whose code the digits start with, if any. */
    public static Optional<Country> countryOf(String digits) {
        return COUNTRIES.stream().filter(c -> digits.startsWith(c.code())).findFirst();
    }

    /** The value to store for a country and the digits typed in the box; "" for an empty box. */
    public static String store(Country country, String typed) {
        String digits = digits(typed);
        if (digits.isEmpty()) {
            return "";
        }
        String number = withoutLeadingZero(digits);
        int max = MAX_TOTAL - country.code().length();
        if (number.length() < MIN_NUMBER || number.length() > max) {
            throw new ValidationException("phone", "Phone: " + number.length() + " digits after the country code "
                    + "(+" + country.code() + "), but a number needs " + MIN_NUMBER + " to " + max + ".");
        }
        return "+" + country.code() + " " + number;
    }

    /** A pasted number that starts with '+': the country it names and the rest of the digits. */
    public static Split fromPasted(String text) {
        String digits = digits(text);
        Country country = countryOf(digits).orElseThrow(() -> new ValidationException("phone",
                "Phone: the country code in \"" + text.strip() + "\" is not in the list."));
        return new Split(country, withoutLeadingZero(digits.substring(country.code().length())));
    }

    /** The parts of a stored number, or empty if the value is empty or an old free-text one. */
    public static Optional<Split> parse(String stored) {
        if (!STORED.matcher(stored).matches()) {
            return Optional.empty();
        }
        int space = stored.indexOf(' ');
        String code = stored.substring(1, space);
        return COUNTRIES.stream().filter(c -> c.code().equals(code)).findFirst()
                .map(c -> new Split(c, stored.substring(space + 1)));
    }

    /** The value itself if it is empty or in the stored form; otherwise a {@link ValidationException}. */
    public static String requireStored(String value) {
        if (!value.isEmpty() && parse(value).isEmpty()) {
            throw new ValidationException("phone", "Phone: \"" + value + "\" is not a stored number "
                    + "(a listed country code, a space, then " + MIN_NUMBER + " or more digits, " + MAX_TOTAL
                    + " at most with the code).");
        }
        return value;
    }

    /** True for a stored value that is not empty and not in the stored form: it must be corrected. */
    public static boolean isOld(String stored) {
        return !stored.isEmpty() && parse(stored).isEmpty();
    }

    /**
     * Reads a search text. Text with letters is no number search. A leading '+' names a country; a leading 0 is
     * dropped. "0" or "-" alone give an inactive key, so they cannot match everyone. Without '+', seven or more
     * digits that start with a listed code also name the start of a whole number, so "60123456789" finds
     * "+60 123456789"; shorter ones do not, or "60" would find a whole country.
     */
    public static Key searchKey(String text) {
        String plain = text.strip();
        String digits = digits(plain);
        if (plain.chars().anyMatch(Character::isLetter) || digits.isEmpty()) {
            return new Key(null, "");
        }
        if (!plain.startsWith("+")) {
            return new Key(null, withoutLeadingZero(digits), whole(digits));
        }
        return countryOf(digits).map(c -> new Key("+" + c.code() + " ",
                withoutLeadingZero(digits.substring(c.code().length())))).orElse(new Key(null, ""));
    }

    private static String whole(String digits) {
        if (digits.length() < WHOLE_MIN_DIGITS) {
            return null;
        }
        return countryOf(digits).map(c -> c.code() + withoutLeadingZero(digits.substring(c.code().length())))
                .orElse(null);
    }
}
