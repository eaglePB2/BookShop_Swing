package bookshop.ui;

import bookshop.export.CsvWriteException;
import java.awt.Component;
import java.sql.SQLException;
import javax.swing.JOptionPane;

/** Plain-language error dialogs. Details go to the console as one line, never a stack trace. */
final class Errors {

    private Errors() {
    }

    static void show(Component parent, Throwable error) {
        System.err.println(error);
        JOptionPane.showMessageDialog(parent, message(error), "Bookshop", JOptionPane.ERROR_MESSAGE);
    }

    static String message(Throwable error) {
        if (error instanceof CsvWriteException) {
            return error.getMessage();
        }
        String state = error instanceof SQLException sql ? String.valueOf(sql.getSQLState()) : "";
        if (state.startsWith("08")) {
            return """
                    The database cannot be reached.

                    Start Docker Desktop, then run this in the project folder:
                        docker compose up -d --wait
                    Then start the application again.""";
        }
        if (state.startsWith("28")) {
            return "The database refused the password in .env.\nSee \"Password problems\" in README.md.";
        }
        return "Something went wrong:\n" + error.getMessage();
    }
}
