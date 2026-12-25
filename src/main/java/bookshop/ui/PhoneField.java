package bookshop.ui;

import bookshop.model.Phone;
import bookshop.model.ValidationException;
import java.awt.FlowLayout;
import java.util.function.Consumer;
import javax.swing.JComboBox;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DocumentFilter;
import javax.swing.text.PlainDocument;

/**
 * A country picker and a box that takes digits only. A typed letter is dropped; a pasted number keeps its digits;
 * pasted text with letters is refused and the box stays as it was; a pasted number starting with '+' picks its
 * country.
 */
final class PhoneField extends JPanel {

    final JComboBox<Phone.Country> country = new JComboBox<>(Phone.COUNTRIES.toArray(new Phone.Country[0]));
    final JTextField number = new JTextField(12);
    private final Consumer<String> refusal;

    /** {@code refusal} is told (later, on the event thread) why a paste was refused. */
    PhoneField(Consumer<String> refusal) {
        super(new FlowLayout(FlowLayout.LEFT, 4, 0));
        this.refusal = refusal;
        country.setName("phoneCountry");
        number.setName("phone");
        ((PlainDocument) number.getDocument()).setDocumentFilter(new DigitsOnly());
        add(country);
        add(number);
    }

    /** The value to store; throws {@link ValidationException} for a number of an implausible length. */
    String stored() {
        return Phone.store((Phone.Country) country.getSelectedItem(), number.getText());
    }

    boolean isEmpty() {
        return number.getText().isEmpty();
    }

    /** Shows a stored number. An empty or old value shows an empty box and the default country. */
    void show(String stored) {
        Phone.Split split = Phone.parse(stored).orElse(new Phone.Split(Phone.DEFAULT, ""));
        country.setSelectedItem(split.country());
        number.setText(split.number());
    }

    private void refuse(String message) {
        SwingUtilities.invokeLater(() -> refusal.accept(message));
    }

    private final class DigitsOnly extends DocumentFilter {

        @Override
        public void insertString(FilterBypass bypass, int offset, String text, AttributeSet attrs)
                throws BadLocationException {
            replace(bypass, offset, 0, text, attrs);
        }

        @Override
        public void replace(FilterBypass bypass, int offset, int length, String text, AttributeSet attrs)
                throws BadLocationException {
            if (text == null || text.isEmpty() || text.chars().allMatch(c -> c >= '0' && c <= '9')) {
                super.replace(bypass, offset, length, text, attrs);
            } else if (text.length() == 1) {
                return; // a typed letter or symbol: nothing happens, not even to a selection
            } else if (text.chars().anyMatch(Character::isLetter)) {
                refuse("Phone: only digits are allowed, but \"" + Ui.excerpt(text, 20) + "\" has letters in it. "
                        + "The phone box was not changed.");
            } else if (text.strip().startsWith("+")) {
                pasteFull(bypass, text);
            } else if (!Phone.digits(text).isEmpty()) {
                super.replace(bypass, offset, length, Phone.digits(text), attrs);
            } // symbols only: nothing happens, not even to a selection
        }

        /** A whole number replaces the box; an unlisted country code refuses it. */
        private void pasteFull(FilterBypass bypass, String text) throws BadLocationException {
            try {
                Phone.Split split = Phone.fromPasted(text);
                country.setSelectedItem(split.country());
                bypass.replace(0, bypass.getDocument().getLength(), split.number(), null);
            } catch (ValidationException e) {
                // the model quotes the whole paste; the page quotes only its start
                refuse("Phone: the country code in \"" + Ui.excerpt(text, 20)
                        + "\" is not in the list. The phone box was not changed.");
            }
        }
    }
}
