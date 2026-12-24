package bookshop.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import bookshop.db.CustomerStore;
import bookshop.db.Database;
import bookshop.db.TestDatabase;
import bookshop.model.CustomerInput;
import java.sql.SQLException;
import javax.swing.JLabel;
import javax.swing.JTable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CustomersPanelTest {

    private Database database;
    private CustomerStore store;
    private CustomersPanel panel;
    private FakePrompts prompts;

    @BeforeEach
    void setUp() throws SQLException {
        database = TestDatabase.fresh();
        store = new CustomerStore(database);
        prompts = new FakePrompts();
        panel = Swing.onEdt(() -> new CustomersPanel(store));
        panel.prompts = prompts;
        reload();
    }

    private void reload() {
        Swing.onEdt(panel::reload);
        Swing.settle(panel);
    }

    private String mode() {
        return Swing.onEdt(() -> Swing.find(panel, "mode", JLabel.class).getText());
    }

    private int selectedRow() {
        return Swing.onEdt(() -> Swing.find(panel, "table", JTable.class).getSelectedRow());
    }

    private String dbRows() throws SQLException {
        return TestDatabase.query(database,
                "SELECT string_agg(id || '|' || name || '|' || phone || '|' || replace(notes, E'\\n', '/') "
                        + "|| '|' || active, ';' ORDER BY id) FROM customer");
    }

    @Test
    void startsInAddModeWithRemoveDisabled() {
        assertEquals("Adding a new customer", mode());
        assertFalse(Swing.enabled(panel, "remove"));
    }

    @Test
    void addSavesAndSelectsTheNewRow() throws SQLException {
        Swing.type(panel, "name", "Aiman Test");
        Swing.type(panel, "phone", "012-3456");
        Swing.type(panel, "notes", "likes maps\nand atlases");
        Swing.click(panel, "save");

        assertEquals("1|Aiman Test|012-3456|likes maps/and atlases|true", dbRows());
        assertEquals(0, selectedRow());
        assertEquals("Editing customer 1 - Aiman Test", mode());
        assertEquals("likes maps and atlases", Swing.cell(panel, 0, 3));
    }

    @Test
    void selectingARowFillsTheFormAndSaveUpdatesIt() throws SQLException {
        store.add(new CustomerInput("Siti Example", "019", "note"));
        reload();

        Swing.selectRow(panel, 0);
        assertEquals("Siti Example", Swing.text(panel, "name"));
        assertEquals("note", Swing.text(panel, "notes"));

        Swing.type(panel, "name", "Siti Changed");
        Swing.click(panel, "save");

        assertEquals("1|Siti Changed|019|note|true", dbRows());
        assertEquals("Siti Changed", Swing.cell(panel, 0, 1));
        assertEquals(0, selectedRow());
    }

    @Test
    void removeAsksByNameAndOnlyActsOnYes() throws SQLException {
        store.add(new CustomerInput("Siti Example", "019", ""));
        reload();
        Swing.selectRow(panel, 0);

        prompts.answer = false;
        Swing.click(panel, "remove");
        assertTrue(prompts.questions.get(0).contains("Siti Example"));
        assertTrue(prompts.questions.get(0).contains("ID 1"));
        assertEquals("1|Siti Example|019||true", dbRows());

        prompts.answer = true;
        Swing.click(panel, "remove");
        assertEquals("1|Siti Example|019||false", dbRows());
        assertEquals(0, Swing.rows(panel));
        assertEquals("Adding a new customer", mode());
        assertFalse(Swing.enabled(panel, "remove"));
    }

    @Test
    void blankNameKeepsWhatWasTyped() throws SQLException {
        Swing.type(panel, "phone", "012");
        Swing.click(panel, "save");

        assertEquals(1, prompts.problems.size());
        assertTrue(prompts.problems.get(0).contains("Name"));
        assertEquals("012", Swing.text(panel, "phone"));
        assertEquals(null, dbRows());
    }

    @Test
    void newClearsTheFormAndTheSelection() throws SQLException {
        store.add(new CustomerInput("Siti Example", "019", "note"));
        reload();
        Swing.selectRow(panel, 0);

        Swing.click(panel, "new");

        assertEquals("", Swing.text(panel, "name"));
        assertEquals(-1, selectedRow());
        assertEquals("Adding a new customer", mode());
    }

    @Test
    void searchByNamePhoneOrIdAndIdSortsAsNumber() throws SQLException {
        for (int i = 1; i <= 11; i++) {
            store.add(new CustomerInput("Customer " + (char) ('A' + i), "phone-" + (char) ('a' + i), ""));
        }
        reload();

        Swing.search(panel, "10");
        assertEquals(1, Swing.rows(panel));
        assertEquals(10, Swing.cell(panel, 0, 0));
        Swing.search(panel, "customer b");
        assertEquals(1, Swing.rows(panel));
        Swing.search(panel, "");

        Swing.sortBy(panel, 0, 2);
        assertEquals(11, Swing.cell(panel, 0, 0));
        assertEquals(1, Swing.cell(panel, 10, 0));
    }
}
