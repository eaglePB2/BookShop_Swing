package bookshop.ui;

import javax.swing.JPanel;
import javax.swing.JTabbedPane;

/** The tabs of the main window. Showing a catalog tab reloads it: other tabs may have changed the data. */
final class MainTabs extends JTabbedPane {

    MainTabs(CatalogPanel<?> customers, CatalogPanel<?> books) {
        addTab("Sales", new JPanel());
        addTab("Customers", customers);
        addTab("Books", books);
        addTab("Reports", new JPanel());
        addChangeListener(e -> {
            if (getSelectedComponent() instanceof CatalogPanel<?> panel) {
                panel.reload();
            }
        });
    }
}
