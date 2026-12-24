package bookshop.ui;

import bookshop.model.Staff;
import java.awt.Image;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;

/** The window after login. Each tab is filled in by a later phase. */
final class MainFrame extends JFrame {

    MainFrame(Staff staff, Image icon) {
        super("Bookshop - " + staff.username());
        setIconImage(icon);
        JTabbedPane tabs = new JTabbedPane();
        for (String title : new String[] {"Sales", "Customers", "Books", "Reports"}) {
            tabs.addTab(title, new JPanel());
        }
        add(tabs);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1000, 650);
        setLocationRelativeTo(null);
    }
}
