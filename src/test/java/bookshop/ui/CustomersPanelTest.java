package bookshop.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import bookshop.db.CustomerStore;
import bookshop.db.Database;
import bookshop.db.TestDatabase;
import bookshop.model.CustomerInput;
import java.sql.SQLException;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CustomersPanelTest {

    private Database database;
    private CustomerStore store;
    private CustomersPanel panel;
    private FakePrompts prompts;
    private PageMessages page;

    @BeforeEach
    void setUp() throws SQLException {
        database = TestDatabase.fresh();
        store = new CustomerStore(database);
        prompts = new FakePrompts();
        panel = Swing.onEdt(() -> new CustomersPanel(store));
        panel.prompts = prompts;
        page = PageMessages.watch(panel);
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
        Swing.type(panel, "phone", "012-345 6789");
        Swing.type(panel, "notes", "likes maps\nand atlases");
        Swing.click(panel, "save");

        assertEquals("1|Aiman Test|+60 123456789|likes maps/and atlases|true", dbRows());
        assertEquals(0, selectedRow());
        assertEquals("Editing customer 1 - Aiman Test", mode());
        assertEquals("likes maps and atlases", Swing.cell(panel, 0, 3));
    }

    @Test
    void selectingARowFillsTheFormAndSaveUpdatesIt() throws SQLException {
        store.add(new CustomerInput("Siti Example", "+65 91234567", "note"));
        reload();

        Swing.selectRow(panel, 0);
        assertEquals("Siti Example", Swing.text(panel, "name"));
        assertEquals("note", Swing.text(panel, "notes"));

        Swing.type(panel, "name", "Siti Changed");
        Swing.click(panel, "save");

        assertEquals("1|Siti Changed|+65 91234567|note|true", dbRows());
        assertEquals("Siti Changed", Swing.cell(panel, 0, 1));
        assertEquals(0, selectedRow());
    }

    @Test
    void removeAsksByNameAndOnlyActsOnYes() throws SQLException {
        store.add(new CustomerInput("Siti Example", "+65 91234567", ""));
        reload();
        Swing.selectRow(panel, 0);

        prompts.answer = false;
        Swing.click(panel, "remove");
        assertTrue(prompts.questions.get(0).contains("Siti Example"));
        assertTrue(prompts.questions.get(0).contains("ID 1"));
        assertEquals("1|Siti Example|+65 91234567||true", dbRows());

        prompts.answer = true;
        Swing.click(panel, "remove");
        assertEquals("1|Siti Example|+65 91234567||false", dbRows());
        assertEquals(0, Swing.rows(panel));
        assertEquals("Adding a new customer", mode());
        assertFalse(Swing.enabled(panel, "remove"));
    }

    @Test
    void blankNameKeepsWhatWasTyped() throws SQLException {
        Swing.type(panel, "phone", "0123456789");
        Swing.click(panel, "save");

        assertEquals(1, page.log.size());
        assertTrue(page.log.get(0).contains("Name"));
        assertTrue(page.marked("name"));
        assertTrue(prompts.problems.isEmpty());
        assertEquals("0123456789", Swing.text(panel, "phone"));
        assertEquals(null, dbRows());
    }

    @Test
    void newClearsTheFormAndTheSelection() throws SQLException {
        store.add(new CustomerInput("Siti Example", "+65 91234567", "note"));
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
            store.add(new CustomerInput("Customer " + (char) ('A' + i), "+60 1234567" + (char) ('0' + i % 10), ""));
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

    // ---- phone

    /** Types or pastes into the phone box the way the keyboard does, then lets the queued refusal run. */
    private void enter(String text) {
        Swing.onEdt(() -> Swing.find(panel, "phone", JTextField.class).replaceSelection(text));
        Swing.onEdt(() -> { });
    }

    private String country() {
        return Swing.onEdt(() -> String.valueOf(Swing.find(panel, "phoneCountry", JComboBox.class).getSelectedItem()));
    }

    private void chooseCountry(String label) {
        Swing.onEdt(() -> {
            JComboBox<?> box = Swing.find(panel, "phoneCountry", JComboBox.class);
            for (int i = 0; i < box.getItemCount(); i++) {
                if (box.getItemAt(i).toString().equals(label)) {
                    box.setSelectedIndex(i);
                }
            }
        });
    }

    private boolean oldShown() {
        return Swing.onEdt(() -> Swing.find(panel, "oldPhone", JPanel.class).isVisible());
    }

    private String oldText() {
        return Swing.onEdt(() -> Swing.find(panel, "oldPhoneValue", JLabel.class).getText());
    }

    @Test
    void aNewCustomerStartsWithMalaysiaAndAnEmptyBox() {
        assertEquals("Malaysia (+60)", country());
        assertEquals("", Swing.text(panel, "phone"));
        assertFalse(oldShown());
    }

    @Test
    void lettersAndSymbolsTypedAreBlocked() {
        for (String key : new String[] {"0", "a", "1", "-", "Z", " ", "2", "+", "é"}) {
            enter(key);
        }

        assertEquals("012", Swing.text(panel, "phone"));
        assertEquals(0, prompts.problems.size());
        assertTrue(page.log.isEmpty());
    }

    @Test
    void aPastedNumberKeepsItsDigits() {
        enter("012-345 6789");

        assertEquals("0123456789", Swing.text(panel, "phone"));
        assertEquals("Malaysia (+60)", country());
    }

    @Test
    void pastedTextWithLettersIsRefusedAndTheBoxIsNotChanged() {
        enter("0123");
        enter("01a2 call me");

        assertEquals("0123", Swing.text(panel, "phone"));
        assertEquals(1, page.log.size());
        assertTrue(page.log.get(0).contains("only digits"), page.log.get(0));
        assertTrue(page.marked("phone"));
        assertTrue(prompts.problems.isEmpty());
    }

    @Test
    void aPastedFullNumberPicksItsCountryAndFillsTheRest() throws SQLException {
        enter("999");
        enter("+65 9123-4567");

        assertEquals("Singapore (+65)", country());
        assertEquals("91234567", Swing.text(panel, "phone"));
        Swing.type(panel, "name", "Siti Example");
        Swing.click(panel, "save");
        assertEquals("1|Siti Example|+65 91234567||true", dbRows());

        Swing.click(panel, "new");
        enter("+673 2345678");
        assertEquals("Brunei (+673)", country());
        assertEquals("2345678", Swing.text(panel, "phone"));
        enter("+60 0123456789");
        assertEquals("Malaysia (+60)", country());
        assertEquals("123456789", Swing.text(panel, "phone"));
    }

    @Test
    void aPastedNumberWithAnUnlistedCodeIsRefused() {
        chooseCountry("Japan (+81)");
        enter("5551234");
        enter("+99 123456789");

        assertEquals("Japan (+81)", country());
        assertEquals("5551234", Swing.text(panel, "phone"));
        assertEquals(1, page.log.size());
        assertTrue(page.log.get(0).contains("country code"), page.log.get(0));
        assertTrue(page.marked("phone"));
        assertTrue(prompts.problems.isEmpty());
    }

    @Test
    void theChosenCountryIsStoredAndShownAgain() throws SQLException {
        chooseCountry("United Kingdom (+44)");
        Swing.type(panel, "name", "Aiman Test");
        Swing.type(panel, "phone", "07911 123456");
        Swing.click(panel, "save");

        assertEquals("1|Aiman Test|+44 7911123456||true", dbRows());
        Swing.click(panel, "new");
        assertEquals("Malaysia (+60)", country());
        Swing.selectRow(panel, 0);
        assertEquals("United Kingdom (+44)", country());
        assertEquals("7911123456", Swing.text(panel, "phone"));
        assertFalse(oldShown());
    }

    @Test
    void aBadLengthNamesTheFieldAndKeepsWhatWasTyped() throws SQLException {
        Swing.type(panel, "name", "Aiman Test");
        Swing.type(panel, "phone", "012-345");
        Swing.click(panel, "save");

        assertEquals(1, page.log.size());
        assertTrue(page.log.get(0).startsWith("Phone:"), page.log.get(0));
        assertTrue(page.marked("phone"));
        assertTrue(prompts.problems.isEmpty());
        assertEquals("012-345".replace("-", ""), Swing.text(panel, "phone"));
        assertEquals("Aiman Test", Swing.text(panel, "name"));
        assertEquals(null, dbRows());

        Swing.type(panel, "phone", "1234567890123456");
        Swing.click(panel, "save");
        assertEquals(2, page.log.size());
        assertTrue(page.marked("phone"));
        assertTrue(prompts.problems.isEmpty());
        assertEquals(null, dbRows());
    }

    @Test
    void anEmptyPhoneIsAllowed() throws SQLException {
        Swing.type(panel, "name", "Aiman Test");
        Swing.click(panel, "save");

        assertEquals("1|Aiman Test|||true", dbRows());
        assertEquals(0, prompts.problems.size());
        assertTrue(page.log.isEmpty());
        assertEquals(0, prompts.questions.size());
    }

    @Test
    void anOldValueIsShownAndKeptUntilItIsCorrected() throws SQLException {
        TestDatabase.insertCustomer(database, "Old Customer", "012-3456", "note");
        store.add(new CustomerInput("New Customer", "+60 123456789", ""));
        reload();

        Swing.selectRow(panel, 0);
        assertTrue(oldShown());
        assertTrue(oldText().contains("012-3456"), oldText());
        assertEquals("", Swing.text(panel, "phone"));
        Swing.selectRow(panel, 1);
        assertFalse(oldShown());
        assertEquals("123456789", Swing.text(panel, "phone"));
        Swing.selectRow(panel, 0);
        assertTrue(oldShown());

        Swing.type(panel, "phone", "0123456789");
        Swing.click(panel, "save");

        assertEquals("1|Old Customer|+60 123456789|note|true;2|New Customer|+60 123456789||true", dbRows());
        assertEquals(0, prompts.questions.size());
        assertFalse(oldShown());
    }

    @Test
    void savingWithoutANumberAsksBeforeTheOldValueIsRemoved() throws SQLException {
        TestDatabase.insertCustomer(database, "Old Customer", "012-3456", "note");
        reload();
        Swing.selectRow(panel, 0);
        Swing.type(panel, "notes", "changed");

        prompts.answer = false;
        Swing.click(panel, "save");
        assertEquals(1, prompts.questions.size());
        assertTrue(prompts.questions.get(0).contains("012-3456"), prompts.questions.get(0));
        assertTrue(prompts.questions.get(0).contains("Old Customer"), prompts.questions.get(0));
        assertEquals("1|Old Customer|012-3456|note|true", dbRows());
        assertTrue(oldShown());

        prompts.answer = true;
        Swing.click(panel, "save");
        assertEquals(2, prompts.questions.size());
        assertEquals("1|Old Customer||changed|true", dbRows());
        assertFalse(oldShown());
    }

    @Test
    void aBadNumberOnAnOldCustomerKeepsTheOldValueAndAsksNothing() throws SQLException {
        TestDatabase.insertCustomer(database, "Old Customer", "012-3456", "");
        reload();
        Swing.selectRow(panel, 0);
        Swing.type(panel, "phone", "12");
        Swing.click(panel, "save");

        assertEquals(1, page.log.size());
        assertTrue(page.marked("phone"));
        assertTrue(prompts.problems.isEmpty());
        assertEquals(0, prompts.questions.size());
        assertEquals("1|Old Customer|012-3456||true", dbRows());
        assertTrue(oldShown());
    }

    @Test
    void newHidesTheOldValue() throws SQLException {
        TestDatabase.insertCustomer(database, "Old Customer", "012-3456", "");
        reload();
        Swing.selectRow(panel, 0);
        Swing.click(panel, "new");

        assertFalse(oldShown());
        Swing.type(panel, "name", "Fresh");
        Swing.click(panel, "save");
        assertEquals(0, prompts.questions.size());
    }

    @Test
    void searchFindsANumberHoweverItIsTypedAndOldValuesToo() throws SQLException {
        store.add(new CustomerInput("Aiman Test", "+60 123456789", ""));
        TestDatabase.insertCustomer(database, "Old Customer", "call after 5", "");
        store.add(new CustomerInput("Siti Example", "+65 91234567", ""));
        reload();

        for (String typed : new String[] {"+60 12-345 6789", "+60123456789", "123456789", "3456789"}) {
            Swing.search(panel, typed);
            assertEquals(1, Swing.rows(panel), typed);
            assertEquals("Aiman Test", Swing.cell(panel, 0, 1), typed);
        }
        Swing.search(panel, "0");
        assertEquals(0, Swing.rows(panel));
        Swing.search(panel, "after");
        assertEquals("Old Customer", Swing.cell(panel, 0, 1));
    }

    @Test
    void theNotesBoxUsesTheSameFontAsTheOtherFields() {
        assertEquals(Swing.onEdt(() -> Swing.find(panel, "name", JTextField.class).getFont()),
                Swing.onEdt(() -> Swing.find(panel, "notes", JTextArea.class).getFont()));
    }

    @Test
    void symbolsOnlyPastedOverASelectionChangeNothing() {
        enter("0123456");
        Swing.onEdt(() -> Swing.find(panel, "phone", JTextField.class).selectAll());
        enter("---");
        enter(" ");
        enter("( ) - ");

        assertEquals("0123456", Swing.text(panel, "phone"));
        assertEquals(0, prompts.problems.size());
        assertTrue(page.log.isEmpty());
    }

    @Test
    void aCustomerWithAnUnlistedCodeIsAnOldValueThatCanBeCorrected() throws SQLException {
        TestDatabase.insertCustomer(database, "Odd Code", "+99 123456789", "");
        reload();

        Swing.selectRow(panel, 0);
        assertTrue(oldShown());
        assertTrue(oldText().contains("+99 123456789"), oldText());
        assertEquals("Malaysia (+60)", country());
        assertEquals("", Swing.text(panel, "phone"));
        Swing.search(panel, "99");
        assertEquals(1, Swing.rows(panel));

        Swing.type(panel, "phone", "0123456789");
        Swing.click(panel, "save");
        assertEquals("1|Odd Code|+60 123456789||true", dbRows());
    }

    @Test
    void searchFindsANumberTypedWithItsCountryCodeButNoPlus() throws SQLException {
        store.add(new CustomerInput("Aiman Test", "+60 123456789", ""));
        store.add(new CustomerInput("Siti Example", "+60 987654321", ""));
        reload();

        for (String typed : new String[] {"60123456789", "60 12-345 6789", "600123456789"}) {
            Swing.search(panel, typed);
            assertEquals(1, Swing.rows(panel), typed);
            assertEquals("Aiman Test", Swing.cell(panel, 0, 1), typed);
        }
        Swing.search(panel, "60");
        assertEquals(0, Swing.rows(panel));
    }
}
