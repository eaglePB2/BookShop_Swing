/******************************************************************************

Group 12 Bookshop Management: Admin Application 

1) Ho Yi En         1211205578 
2) Ng Jia Sheng     1211205959 
3) Yew Xiong Wei    1211205424 
4) Tan Guan Shao    1211205341

View.java -- View the column with checkbox filter, min requirement: 8 components, thanks lol

*******************************************************************************/

// import awts

//This is for designing the border layout.
import java.awt.BorderLayout;

//This is unlocking the custom colors.
import java.awt.Color;
import java.awt.Dimension;
//This is unlocking the font styles.
import java.awt.Font;

import java.awt.Image;
import java.awt.Toolkit;
//These are action event unlocker.
import java.awt.event.ActionListener;
import java.awt.event.MouseAdapter;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.awt.event.ActionEvent;

import java.util.ArrayList;
import java.util.List;

//Swing essential components:
import javax.swing.JFrame;
import javax.swing.JPanel;

import javax.swing.JLabel;
import javax.swing.JMenuBar;
import javax.swing.JOptionPane;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JCheckBox;

//Swing not-essential components:
import javax.swing.ImageIcon;
import javax.swing.BoxLayout;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableColumn;
import javax.swing.table.TableColumnModel;
import javax.swing.table.TableModel;
import javax.swing.table.TableRowSorter;

import java.awt.event.MouseEvent;

public class View extends JFrame {

    private TableRowSorter<TableModel> sorter;

    public static void main(String[] args) throws Exception {

        View frame = new View();
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

    }

    // Constant array, for JComboBox if needed
    String[] ComBoxContents1 = { "String1", "String2" };

    // Decimal Format, for god sake keep that unchanged
    // private static final DecimalFormat decfor = new DecimalFormat("0.00");

    // Font Style, comment that line if not needed
    Font font1 = new Font("Calibri", Font.BOLD + Font.ITALIC, 40);

    // Image Load, comment that line if not needed
    ImageIcon Logoicon = new ImageIcon(getClass().getResource("image/view.png"));
    Image Logo2Image = Logoicon.getImage().getScaledInstance(100, 100, Image.SCALE_SMOOTH);
    ImageIcon resizedLogoIcon = new ImageIcon(Logo2Image);
    JLabel Logo2img = new JLabel(resizedLogoIcon);

    Image icon = Toolkit.getDefaultToolkit().getImage("image/Iconlogo.png");

    // Essential Components
    private JPanel p1, p2, p3, sp1; // sp stands for sub-panel
    private JLabel l1, lp1; // lp stands for label-picture
    private JCheckBox cb1, cb2, cb3, cb4, cb5, cb6;
    private JTable tb1;
    private JScrollPane sclp1;

    // Initial Constructor
    public View() {
        // yes you need titles
        setTitle("View Book List | Bookshop Management System");

        // comment uneeded ones, adding panel should set in constructor as they must be
        // the last to add
        setLabel();
        setCheckBox();
        setTextField();
        setMenu();
        setTable();
        // No matter that, panel 100% should be last.
        setPanel();

        // add with borderlayout
        add(p1, BorderLayout.NORTH); // <NORTH | WEST | CENTER | EAST | SOUTH>
        add(p2, BorderLayout.CENTER);
        add(p3, BorderLayout.SOUTH);

 

        // The windows icon is set here.
        setIconImage(icon);

        // The windows icon is set here.
        setIconImage(icon);

        // Don't touch them
        setVisible(true);
        pack();
        setResizable(false); // Disable frame resizing
        setLocationRelativeTo(null);

        this.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {

                dispose();

                // Make the MainApp.java frame visible again
                MainApp.getInstance().setVisible(true);
            }
        });
    }

    public void setPanel() {
        // initial
        p1 = new JPanel(); // remove GridLayout if not needed
        p2 = new JPanel();
        p3 = new JPanel();
        sp1 = new JPanel();

        // add elements

        p1.add(lp1);
        p1.add(l1);

        sp1.setLayout(new BoxLayout(sp1, BoxLayout.X_AXIS));
        sp1.add(cb1);
        sp1.add(cb2);
        sp1.add(cb3);
        sp1.add(cb4);
        sp1.add(cb5);
        sp1.add(cb6);

        p2.setLayout(new BoxLayout(p2, BoxLayout.Y_AXIS));
        p2.add(sp1);

        p3.add(sclp1);

    }

    public void setLabel() {
        // initial
        lp1 = Logo2img;
        l1 = new JLabel("You can view all the book here", JLabel.CENTER);

        // set specific font here
        l1.setFont(font1);

        // set specific color here
        l1.setForeground(Color.pink);
        // l1.setBackground(Color.BLUE);
    }


    public void setCheckBox() {
        cb1 = new JCheckBox("ISBN Number", true);
        cb2 = new JCheckBox("Book Name", true);
        cb3 = new JCheckBox("Author Name", true);
        cb4 = new JCheckBox("Categpory name", true);
        cb5 = new JCheckBox("Publish Date", true);
        cb6 = new JCheckBox("Price", true);

        // Assign the ActionListener to the checkboxes
        cb1.addActionListener(checkboxListener);
        cb2.addActionListener(checkboxListener);
        cb3.addActionListener(checkboxListener);
        cb4.addActionListener(checkboxListener);
        cb5.addActionListener(checkboxListener);
        cb6.addActionListener(checkboxListener);

    }

    // Create a list to store the column indices
    List<Integer> hiddenColumns = new ArrayList<>();

    // ActionListener for checkboxes
    ActionListener checkboxListener = new ActionListener() {
        @Override
        public void actionPerformed(ActionEvent e) {
            JCheckBox checkbox = (JCheckBox) e.getSource(); // Get the checkbox that triggered the event

            if (!checkbox.isSelected()) {
                // Checkbox is selected, add the column index to the hiddenColumns list
                if (checkbox == cb1) {
                    hiddenColumns.add(0); // Add column index for cb1
                } else if (checkbox == cb2) {
                    hiddenColumns.add(1); // Add column index for cb2
                } else if (checkbox == cb3) {
                    hiddenColumns.add(2); // Add column index for cb3
                } else if (checkbox == cb4) {
                    hiddenColumns.add(3); // Add column index for cb4
                } else if (checkbox == cb5) {
                    hiddenColumns.add(4); // Add column index for cb5
                } else if (checkbox == cb6) {
                    hiddenColumns.add(5); // Add column index for cb6
                }
            } else {
                // Checkbox is deselected, remove the column index from the hiddenColumns list
                if (checkbox == cb1) {
                    hiddenColumns.remove(Integer.valueOf(0)); // Remove column index for cb1
                } else if (checkbox == cb2) {
                    hiddenColumns.remove(Integer.valueOf(1)); // Remove column index for cb2
                } else if (checkbox == cb3) {
                    hiddenColumns.remove(Integer.valueOf(2)); // Remove column index for cb3
                } else if (checkbox == cb4) {
                    hiddenColumns.remove(Integer.valueOf(3)); // Remove column index for cb4
                } else if (checkbox == cb5) {
                    hiddenColumns.remove(Integer.valueOf(4)); // Remove column index for cb5
                } else if (checkbox == cb6) {
                    hiddenColumns.remove(Integer.valueOf(5)); // Remove column index for cb6
                }
            }

            // Call the method to show/hide columns based on the updated hiddenColumns list
            updateColumnVisibility();
        }
    };

    // Method to show/hide columns based on the hiddenColumns list
    private void updateColumnVisibility() {
        TableColumnModel columnModel = tb1.getColumnModel();
        int visibleColumnCount = columnModel.getColumnCount() - hiddenColumns.size(); // Number of visible columns
        int equalWidth = tb1.getWidth() / visibleColumnCount; // Calculate equal width

        // Iterate over all columns in the table
        for (int i = 0; i < columnModel.getColumnCount(); i++) {
            TableColumn column = columnModel.getColumn(i);

            if (hiddenColumns.contains(i)) {
                // Column index is in the hiddenColumns list, hide the column
                column.setMinWidth(0);
                column.setMaxWidth(0);
                column.setWidth(0);
                column.setPreferredWidth(0);
            } else {
                // Column index is not in the hiddenColumns list, show the column
                column.setMinWidth(equalWidth);
                column.setMaxWidth(equalWidth);
                column.setWidth(equalWidth);
                column.setPreferredWidth(equalWidth);
            }
        }
    }

    public void setTextField() {
    }

    public void setMenu() {
        // Create the menu bar using the MenuCreator class
        JMenuBar menuBar = MenuCreator.createMenu(this);

        // Set the menu bar for the frame
        setJMenuBar(menuBar);
    }

    public void setTable() {
        // initial
        tb1 = new JTable();
        sclp1 = new JScrollPane(tb1);

        // set table size
        tb1.setPreferredScrollableViewportSize(new Dimension(1280, 720));
        tb1.setFillsViewportHeight(true);

        // set table model
        DefaultTableModel model = new DefaultTableModel() {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false; // Disable cell editing
            }
        };
        tb1.setModel(model);
        tb1.getTableHeader().setReorderingAllowed(false);

        // Enable row sorting
        sorter = new TableRowSorter<>(model);
        tb1.setRowSorter(sorter);

        // set table column
        model.addColumn("ISBN Number");
        model.addColumn("Book Name");
        model.addColumn("Author Name");
        model.addColumn("Category Name");
        model.addColumn("Publish Date");
        model.addColumn("Price");

        // Read data from file and add rows to the table
        try (BufferedReader reader = new BufferedReader(new FileReader("database/records.txt"))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String[] rowData = line.split(" \\| ");
                model.addRow(rowData);
            }
        } catch (IOException e) {
            e.printStackTrace();
            JOptionPane.showMessageDialog(this, "Error occured while reading records from file. Please try again.",
                    "Unexpected Error", JOptionPane.ERROR_MESSAGE);
        }

        // Enable row sorting
        TableRowSorter<TableModel> sorter = new TableRowSorter<>(model);
        tb1.setRowSorter(sorter);

        // Add mouse listener to table header for sorting
        tb1.getTableHeader().addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent me) {
                int columnIndex = tb1.columnAtPoint(me.getPoint());
                sorter.toggleSortOrder(columnIndex);
            }
        });

    }

}