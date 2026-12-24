package bookshop.ui;

import javax.swing.JPanel;
import javax.swing.JTabbedPane;

/** The tabs of the main window. Showing a tab that is {@link Reloadable} reloads it: other tabs may have changed the data. */
final class MainTabs extends JTabbedPane {

    MainTabs(JPanel sales, CatalogPanel<?> customers, CatalogPanel<?> books, ReportsPanel reports) {
        CatalogPanel.matchFormHeights(customers, books);
        addTab("Sales", sales);
        addTab("Customers", customers);
        addTab("Books", books);
        addTab("Reports", reports);
        addChangeListener(e -> {
            if (getSelectedComponent() instanceof Reloadable panel) {
                panel.reload();
            }
        });
    }
}
