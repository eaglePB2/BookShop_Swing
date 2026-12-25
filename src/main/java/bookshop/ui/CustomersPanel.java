package bookshop.ui;

import bookshop.db.CustomerStore;
import bookshop.db.RecordNotFoundException;
import bookshop.model.Customer;
import bookshop.model.CustomerInput;
import bookshop.model.Phone;
import bookshop.model.ValidationException;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.sql.SQLException;
import java.util.List;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;

/** The Customers tab. */
final class CustomersPanel extends CatalogPanel<Customer> {

    private static final String[] HEADERS = {"ID", "Name", "Phone", "Notes"};
    private static final Class<?>[] TYPES = {Integer.class, String.class, String.class, String.class};

    private final CustomerStore store;
    private final JTextField name = new JTextField(24);
    private final PhoneField phone = new PhoneField(message -> reject("phone", message));
    private final JLabel oldValue = new JLabel();
    private final JLabel oldHelp = new JLabel("Please correct it: choose the country and type the number.");
    private final JPanel oldPhone = new JPanel(new GridLayout(0, 1));
    /** The old free-text phone of the customer being edited, or null. It is never lost without a yes. */
    private String old;
    private final JTextArea notes = new JTextArea(3, 40);

    CustomersPanel(CustomerStore store) {
        super("Search name, phone or ID:", new RowsModel(HEADERS, TYPES, 0), 50, 200, 120, 400);
        this.store = store;
        name.setName("name");
        notes.setName("notes");
        notes.setFont(name.getFont());
        notes.setLineWrap(true);
        notes.setWrapStyleWord(true);
        FormGrid form = new FormGrid();
        form.field(0, "Na&me", name, 1);
        form.field(2, "P&hone", phone, 1);
        form.nextRow();
        oldPhone.setName("oldPhone");
        oldValue.setName("oldPhoneValue");
        oldValue.setForeground(new Color(0xA00000));
        oldPhone.add(oldValue);
        oldPhone.add(oldHelp);
        oldPhone.setVisible(false);
        form.note(2, oldNoteSlot(), 1);
        form.nextRow();
        form.field(0, "N&otes", new JScrollPane(notes), 3);
        setForm(form.build());
    }

    @Override
    List<Customer> rows(String text) throws SQLException {
        return store.search(text);
    }

    @Override
    Object[] cells(Customer c) {
        return new Object[] {c.id(), c.name(), c.phone(), c.notes().replaceAll("\\s+", " ")};
    }

    @Override
    int idOf(Customer customer) {
        return customer.id();
    }

    @Override
    void fill(Customer c) {
        name.setText(c.name());
        phone.show(c.phone());
        showOld(Phone.isOld(c.phone()) ? c.phone() : null);
        notes.setText(c.notes());
        notes.setCaretPosition(0);
    }

    @Override
    void clearForm() {
        name.setText("");
        phone.show("");
        showOld(null);
        notes.setText("");
    }

    private void showOld(String value) {
        old = value;
        oldValue.setText(value == null ? "" : "Old phone value: " + value);
        oldPhone.setVisible(value != null);
        oldPhone.revalidate();
    }

    /** Holds the note and always asks for the room of its two lines, shown or not, so the form never changes height. */
    private JPanel oldNoteSlot() {
        JPanel slot = new JPanel(new BorderLayout()) {
            @Override
            public Dimension getPreferredSize() {
                Dimension line = oldHelp.getPreferredSize();
                return new Dimension(line.width, 2 * line.height);
            }
        };
        slot.add(oldPhone, BorderLayout.NORTH);
        return slot;
    }

    @Override
    String addingText() {
        return "Adding a new customer";
    }

    @Override
    String editingText(Customer c) {
        return "Editing customer " + c.id() + " - " + c.name();
    }

    @Override
    String removeText(Customer c) {
        return "Remove " + c.name() + " (ID " + c.id() + ")?\nThey are hidden from the lists; old sales keep them.";
    }

    @Override
    void deactivate(int id) throws SQLException {
        store.deactivate(id);
    }

    @Override
    void save() {
        CustomerInput input;
        try {
            input = new CustomerInput(name.getText(), phone.stored(), notes.getText());
        } catch (ValidationException e) {
            reject(e.field(), e.getMessage());
            return;
        }
        clearMessage();
        if (old != null && phone.isEmpty() && !prompts.confirm(this, "Remove the old phone value \"" + old
                + "\" from " + input.name() + "?\nIt is not a valid number and will be lost.")) {
            return;
        }
        Integer id = editing == null ? null : editing.id();
        run(() -> id == null ? store.add(input) : store.update(id, input),
                saved -> load(saved, true), this::saveFailed);
    }

    private void saveFailed(Throwable error) {
        if (error instanceof RecordNotFoundException) {
            prompts.invalid(this, error.getMessage());
        } else {
            prompts.error(this, error);
        }
    }
}
