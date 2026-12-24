package bookshop.ui;

import bookshop.db.CustomerStore;
import bookshop.db.RecordNotFoundException;
import bookshop.model.Customer;
import bookshop.model.CustomerInput;
import bookshop.model.ValidationException;
import java.sql.SQLException;
import java.util.List;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;

/** The Customers tab. */
final class CustomersPanel extends CatalogPanel<Customer> {

    private static final String[] HEADERS = {"ID", "Name", "Phone", "Notes"};
    private static final Class<?>[] TYPES = {Integer.class, String.class, String.class, String.class};

    private final CustomerStore store;
    private final JTextField name = new JTextField(24);
    private final JTextField phone = new JTextField(14);
    private final JTextArea notes = new JTextArea(3, 40);

    CustomersPanel(CustomerStore store) {
        super("Search name, phone or ID:", new RowsModel(HEADERS, TYPES), 50, 200, 120, 400);
        this.store = store;
        name.setName("name");
        phone.setName("phone");
        notes.setName("notes");
        notes.setLineWrap(true);
        notes.setWrapStyleWord(true);
        FormGrid form = new FormGrid();
        form.field(0, "Na&me", name, 1);
        form.field(2, "P&hone", phone, 1);
        form.nextRow();
        form.field(0, "N&otes", new JScrollPane(notes), 3);
        setForm(form.panel);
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
        phone.setText(c.phone());
        notes.setText(c.notes());
        notes.setCaretPosition(0);
    }

    @Override
    void clearForm() {
        name.setText("");
        phone.setText("");
        notes.setText("");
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
            input = new CustomerInput(name.getText(), phone.getText(), notes.getText());
        } catch (ValidationException e) {
            reject(e.field(), e.getMessage());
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
