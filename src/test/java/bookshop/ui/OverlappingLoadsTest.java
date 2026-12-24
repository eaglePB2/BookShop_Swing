package bookshop.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import javax.swing.JLabel;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Loads that overlap: the newest wins, nothing stale is shown, the buttons wait for all work. */
class OverlappingLoadsTest {

    private static final List<String> BUTTONS = List.of("find", "clear", "new", "save");

    private GatedPanel panel;

    @BeforeEach
    void setUp() {
        panel = Swing.onEdt(GatedPanel::new);
    }

    /** Types the text and presses Enter, without waiting for the load. */
    private static void enter(GatedPanel panel, String text) {
        Swing.onEdt(() -> {
            JTextField field = Swing.find(panel, "search", JTextField.class);
            field.setText(text);
            field.postActionEvent();
        });
    }

    private void assertButtons(boolean enabled) {
        for (String name : BUTTONS) {
            assertEquals(enabled, Swing.enabled(panel, name), name);
        }
    }

    @Test
    void enterWhileBusyStillRunsTheNewSearchAndItsAnswerIsShown() throws InterruptedException {
        panel.hold("old");
        enter(panel, "old");
        panel.awaitStarted("old");

        enter(panel, "new");
        panel.awaitStarted("new");
        panel.awaitFinished();

        assertEquals(1, Swing.rows(panel));
        assertEquals("new", Swing.cell(panel, 0, 0));

        // The older answer arrives last and must not replace the newer one.
        panel.release("old");
        panel.awaitFinished();
        assertEquals(1, Swing.rows(panel));
        assertEquals("new", Swing.cell(panel, 0, 0));
        assertEquals("new", Swing.text(panel, "search"));
    }

    @Test
    void aSavedRowIsStillSelectedWhenANewerLoadReplacesTheLoadThatWasToSelectIt() throws InterruptedException {
        Swing.type(panel, "search", "x");
        panel.hold("x");
        // What a save does once the record is stored: reload and select it. The row "y" is the one it names.
        Swing.onEdt(() -> panel.load("y".hashCode(), true));
        panel.awaitStarted("x");

        enter(panel, "y");
        panel.awaitStarted("y");
        panel.awaitFinished();
        panel.release("x");
        panel.awaitFinished();

        assertEquals("Editing y", Swing.onEdt(() -> Swing.find(panel, "mode", JLabel.class).getText()));
        assertEquals(0, Swing.onEdt(() -> Swing.find(panel, "table", JTable.class).getSelectedRow()));
    }

    @Test
    void theRowToSelectIsDroppedWhenTheNewestLoadFailsForGood() throws InterruptedException {
        FakePrompts prompts = new FakePrompts();
        panel.prompts = prompts;
        Swing.type(panel, "search", "boom");
        Swing.onEdt(() -> panel.load("y".hashCode(), true));
        panel.awaitFinished();
        assertEquals(1, prompts.errors.size());

        enter(panel, "y");
        panel.awaitFinished();

        assertEquals(1, Swing.rows(panel));
        assertEquals(-1, Swing.onEdt(() -> Swing.find(panel, "table", JTable.class).getSelectedRow()));
        assertEquals("Adding", Swing.onEdt(() -> Swing.find(panel, "mode", JLabel.class).getText()));
    }

    @Test
    void anOlderAnswerArrivingAfterANewerOneIsNotShown() throws InterruptedException {
        panel.hold("old");
        panel.hold("new");
        enter(panel, "old");
        panel.awaitStarted("old");
        enter(panel, "new");
        panel.awaitStarted("new");

        panel.release("new");
        panel.awaitFinished();
        panel.release("old");
        panel.awaitFinished();

        assertEquals(1, Swing.rows(panel));
        assertEquals("new", Swing.cell(panel, 0, 0));
    }

    @Test
    void buttonsStayDisabledUntilAllWorkHasFinished() throws InterruptedException {
        panel.hold("old");
        panel.hold("new");
        enter(panel, "old");
        panel.awaitStarted("old");
        enter(panel, "new");
        panel.awaitStarted("new");
        assertButtons(false);
        assertFalse(Swing.enabled(panel, "remove"));

        panel.release("new");
        panel.awaitFinished();
        assertButtons(false);

        panel.release("old");
        panel.awaitFinished();
        assertButtons(true);
    }

    @Test
    void changingTabWhileBusyReloadsWithTheNewestTextAndKeepsItsAnswer() throws InterruptedException {
        GatedPanel books = Swing.onEdt(GatedPanel::new);
        JTabbedPane tabs = Swing.onEdt(() -> new MainTabs(new javax.swing.JPanel(), panel, books, new ReportsPanel(null, null, null)));
        books.hold("old");
        books.hold("new");
        enter(books, "old");
        books.awaitStarted("old");
        Swing.type(books, "search", "new");

        Swing.onEdt(() -> tabs.setSelectedComponent(books));
        books.awaitStarted("new");
        books.release("new");
        books.awaitFinished();
        books.release("old");
        books.awaitFinished();

        assertEquals("new", Swing.cell(books, 0, 0));
        assertTrue(Swing.enabled(books, "find"));
    }
}
