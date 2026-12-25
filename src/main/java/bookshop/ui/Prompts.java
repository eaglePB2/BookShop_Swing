package bookshop.ui;

import java.awt.Component;
import javax.swing.JOptionPane;

/** Every question or message a panel puts to the user. Tests swap this for one that does not open dialogs. */
interface Prompts {

    boolean confirm(Component parent, String message);

    /**
     * A refusal that belongs to no field on the page: something changed elsewhere, or a name chosen in a file
     * dialog. A mistake in a field is shown on the page by {@code WorkPanel.reject}, not here.
     */
    void invalid(Component parent, String message);

    /** Something finished that the user should know about, with no wrong input behind it. */
    void info(Component parent, String message);

    void error(Component parent, Throwable error);

    Prompts DIALOGS = new Prompts() {
        @Override
        public boolean confirm(Component parent, String message) {
            return JOptionPane.showConfirmDialog(parent, message, "Bookshop", JOptionPane.YES_NO_OPTION,
                    JOptionPane.QUESTION_MESSAGE) == JOptionPane.YES_OPTION;
        }

        @Override
        public void invalid(Component parent, String message) {
            JOptionPane.showMessageDialog(parent, message, "Bookshop", JOptionPane.WARNING_MESSAGE);
        }

        @Override
        public void info(Component parent, String message) {
            JOptionPane.showMessageDialog(parent, message, "Bookshop", JOptionPane.INFORMATION_MESSAGE);
        }

        @Override
        public void error(Component parent, Throwable error) {
            Errors.show(parent, error);
        }
    };
}
