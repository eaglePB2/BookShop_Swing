package bookshop.ui;

import bookshop.db.StaffStore;
import bookshop.model.Staff;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.Image;
import java.awt.Window;
import java.util.Arrays;
import java.util.Optional;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;

/** Logs a staff member in, or creates the first account when there is none. */
final class LoginDialog extends JDialog {

    private final StaffStore store;
    private final boolean firstRun;
    private final JTextField username = new JTextField(18);
    private final JPasswordField password = new JPasswordField(18);
    private final JPasswordField confirm = new JPasswordField(18);
    private final JLabel status = new JLabel(" ");
    private final JButton submit;
    private Staff staff;
    private boolean accountExists;

    private LoginDialog(StaffStore store, boolean firstRun, Image icon) {
        super((Window) null, firstRun ? "Create the first account" : "Log in", ModalityType.APPLICATION_MODAL);
        this.store = store;
        this.firstRun = firstRun;
        this.submit = new JButton(firstRun ? "Create account" : "Log in");
        setIconImage(icon);
        add(form(), BorderLayout.CENTER);
        add(footer(), BorderLayout.SOUTH);
        getRootPane().setDefaultButton(submit);
        submit.addActionListener(event -> submit());
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        pack();
        setResizable(false);
        setLocationRelativeTo(null);
    }

    /** Blocks until the user logs in (returns the account) or closes the dialog (empty). */
    static Optional<Staff> ask(StaffStore store, boolean firstRun, Image icon) {
        LoginDialog dialog = new LoginDialog(store, firstRun, icon);
        dialog.setVisible(true);
        if (dialog.accountExists) {
            return ask(store, false, icon);
        }
        return Optional.ofNullable(dialog.staff);
    }

    private JPanel form() {
        JPanel form = new JPanel(new GridLayout(0, 2, 8, 8));
        form.setBorder(BorderFactory.createEmptyBorder(16, 16, 8, 16));
        addRow(form, "Username", 'U', username);
        addRow(form, "Password", 'P', password);
        if (firstRun) {
            addRow(form, "Confirm password", 'C', confirm);
        }
        return form;
    }

    private static void addRow(JPanel form, String text, char mnemonic, JTextField field) {
        JLabel label = new JLabel(text);
        label.setDisplayedMnemonic(mnemonic);
        label.setLabelFor(field);
        form.add(label);
        form.add(field);
    }

    private JPanel footer() {
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.add(submit);
        JPanel footer = new JPanel(new BorderLayout());
        footer.setBorder(BorderFactory.createEmptyBorder(0, 16, 8, 11));
        footer.add(status, BorderLayout.NORTH);
        footer.add(buttons, BorderLayout.SOUTH);
        return footer;
    }

    private void submit() {
        String name = username.getText();
        char[] secret = password.getPassword();
        String problem = firstRun ? newAccountProblem(name, secret) : null;
        if (problem != null) {
            status.setText(problem);
            return;
        }
        submit.setEnabled(false);
        status.setText("Please wait...");
        Background.run(() -> authenticate(name, secret), this::finish, this::fail);
    }

    private String newAccountProblem(String name, char[] secret) {
        if (name.isBlank() || secret.length == 0) {
            return "Enter a username and a password.";
        }
        return Arrays.equals(secret, confirm.getPassword()) ? null : "The passwords do not match.";
    }

    private Optional<Staff> authenticate(String name, char[] secret) throws Exception {
        try {
            return firstRun ? Optional.of(store.createFirst(name, secret)) : store.login(name, secret);
        } finally {
            Arrays.fill(secret, '\0');
        }
    }

    private void finish(Optional<Staff> result) {
        if (result.isPresent()) {
            staff = result.get();
            dispose();
            return;
        }
        submit.setEnabled(true);
        status.setText("Wrong username or password.");
        password.setText("");
        password.requestFocusInWindow();
    }

    private void fail(Throwable error) {
        if (error instanceof StaffStore.AccountExistsException) {
            JOptionPane.showMessageDialog(this, "An account already exists. Log in with it.");
            accountExists = true;
            dispose();
            return;
        }
        submit.setEnabled(true);
        status.setText(" ");
        Errors.show(this, error);
    }
}
