package bookshop.ui;

import javax.swing.JPanel;
import javax.swing.JTabbedPane;

/** The tabs of the main window. Showing a tab that is {@link Reloadable} reloads it: other tabs may have changed the data. */
final class MainTabs extends JTabbedPane {

    MainTabs(JPanel sales, CatalogPanel<?> customers, CatalogPanel<?> books) {
        addTab("Sales", sales);
        addTab("Customers", customers);
        addTab("Books", books);
        addTab("Reports", new JPanel());
        addChangeListener(e -> {
            if (getSelectedComponent() instanceof Reloadable panel) {
                panel.reload();
            }
        });
    }
}
