package bookshop.ui;

import bookshop.db.Database;
import bookshop.db.Importer;
import bookshop.db.Settings;
import bookshop.db.StaffStore;
import bookshop.model.ImportReport;
import java.awt.Image;
import java.util.Objects;
import javax.swing.ImageIcon;
import javax.swing.JOptionPane;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.UIManager;
import javax.swing.UnsupportedLookAndFeelException;

/** Prepares the database, then shows the login and the main window. */
public final class Startup {

    private record Ready(Database database, StaffStore store, ImportReport report, boolean firstRun) {
    }

    private Startup() {
    }

    /** Call on the event thread. */
    public static void launch() {
        useSystemLookAndFeel();
        Background.run(Startup::prepare, Startup::open, error -> {
            Errors.show(null, error);
            System.exit(1);
        });
    }

    private static void useSystemLookAndFeel() {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (ReflectiveOperationException | UnsupportedLookAndFeelException e) {
            System.err.println("Using the default look and feel: " + e);
        }
    }

    private static Ready prepare() throws Exception {
        Database database = new Database(Settings.load());
        database.applySchema();
        ImportReport report = Importer.importIfEmpty(database);
        StaffStore store = new StaffStore(database);
        return new Ready(database, store, report, !store.hasStaff());
    }

    private static void open(Ready ready) {
        showProblems(ready.report());
        Image icon = new ImageIcon(Objects.requireNonNull(
                Startup.class.getResource("/image/Iconlogo.png"))).getImage();
        LoginDialog.ask(ready.store(), ready.firstRun(), icon)
                .ifPresentOrElse(staff -> new MainFrame(staff, icon, ready.database()).setVisible(true), () -> System.exit(0));
    }

    private static void showProblems(ImportReport report) {
        if (report.problems().isEmpty()) {
            return;
        }
        String text = String.join("\n", report.problems());
        System.err.println(text);
        JTextArea area = new JTextArea("These lines were not imported:\n\n" + text, 12, 60);
        area.setEditable(false);
        JOptionPane.showMessageDialog(null, new JScrollPane(area), "Import problems", JOptionPane.WARNING_MESSAGE);
    }
}
