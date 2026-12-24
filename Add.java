/******************************************************************************

Group 12 Bookshop Management: Admin Application 

1) Ho Yi En         1211205578 
2) Ng Jia Sheng     1211205959 
3) Yew Xiong Wei    1211205424 
4) Tan Guan Shao    1211205341

Add.java -- View the table, and add the book.

*******************************************************************************/


// import awts

//This is for designing the border layout.
import java.awt.BorderLayout;

//This is unlocking the custom colors.
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
//This is unlocking the font styles.
import java.awt.Font;

//This is unlocking the GRID Layout, specifically.
import java.awt.GridLayout;

import java.awt.Image;
import java.awt.Toolkit;
//These are action event unlocker.
import java.awt.event.ActionListener;
import java.awt.event.MouseAdapter;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.awt.event.ActionEvent;

import java.util.Vector;

//Swing essential components:
import javax.swing.JFrame;
import javax.swing.JPanel;

import javax.swing.JLabel;
import javax.swing.JMenuBar;
import javax.swing.JOptionPane;
import javax.swing.JButton;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JComboBox;
import javax.swing.JTextField;

//Swing not-essential components:
import javax.swing.ImageIcon;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableModel;
import javax.swing.table.TableRowSorter;

import java.awt.event.MouseEvent;

public class Add extends JFrame {

    public static void main(String[] args) throws Exception {

        Add frame = new Add();
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

    }

    // Constant array, for JComboBox if needed
    Vector<String> CategoryList = new Vector<>();

    // Font Style, comment that line if not needed
    Font font1 = new Font("Calibri", Font.BOLD + Font.ITALIC, 40);
    Font font2 = new Font("Calibri", Font.BOLD, 15);

    // Image Load, comment that line if not needed
    ImageIcon Logoicon = new ImageIcon(getClass().getResource("image/Logo.jpg"));
    Image Logo2Image = Logoicon.getImage().getScaledInstance(100, 100, Image.SCALE_SMOOTH);
    ImageIcon resizedLogoIcon = new ImageIcon(Logo2Image);
    JLabel Logo2img = new JLabel(resizedLogoIcon);

    Image icon = Toolkit.getDefaultToolkit().getImage("image/Iconlogo.png");
    DefaultTableModel model;

    // Essential Components
    private JPanel p1, p2, p3, sp1, sp2, ssp1, ssp2; // sp stands for sub-panel
    private JLabel l1, l2, l3, l4, l5, l6, l7, lp1; // lp stands for label-picture
    private JButton b1, b2, b3;
    private JComboBox<String> cbb1; // <String> is needed to override the warning
    private JTextField t1, t2, t3, t4, t5, t6;
    private JTable tb1;
    private JScrollPane sclp1;

    // Initial Constructor
    public Add() {
        // yes you need titles
        setTitle("Add Books | Bookshop Management System");

        // read the categories from txt files.
        readCategories();
        // comment uneeded ones, adding panel should set in constructor as they must be
        // the last to add
        setLabel();
        setButton();
        setComboBox();
        setTextField();
        setMenu();
        setTable();
        // No matter that, panel 100% should be last.
        setPanel();

        // add with borderlayout
        add(p1, BorderLayout.NORTH); // <NORTH | WEST | CENTER | EAST | SOUTH>
        add(p2, BorderLayout.CENTER);
        add(p3, BorderLayout.SOUTH);

 

        // The windows icon is set here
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

    public class InvalidFormatException extends Exception {
        public InvalidFormatException(String message) {
            super(message);
        }
    }

    public void readCategories() {
        try (BufferedReader reader = new BufferedReader(new FileReader("database/categories.txt"))) {
            String line;
            while ((line = reader.readLine()) != null) {
                CategoryList.add(line);
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public void setPanel() {
        // initial
        p1 = new JPanel();
        p2 = new JPanel(new GridLayout(1, 1));
        p3 = new JPanel();

        sp1 = new JPanel();
        sp2 = new JPanel();

        ssp1 = new JPanel();
        ssp2 = new JPanel();

        ssp2.setLayout(new FlowLayout(FlowLayout.RIGHT));
        ssp2.add(b1);

        ssp1.setLayout(new GridLayout(2, 3));
        ssp1.add(l2);
        ssp1.add(t1);
        ssp1.add(l3);
        ssp1.add(t2);
        ssp1.add(l4);
        ssp1.add(t3);
        ssp1.add(l5);
        ssp1.add(cbb1);
        ssp1.add(l6);
        ssp1.add(t5);
        ssp1.add(l7);
        ssp1.add(t6);

        sp2.setLayout(new FlowLayout(FlowLayout.LEFT));
        sp2.add(ssp1);

        sp1.setLayout(new GridLayout(1, 1));
        sp1.add(ssp1);

        p3.setLayout(new BorderLayout());
        p3.add(ssp1, BorderLayout.NORTH);
        p3.add(ssp2, BorderLayout.CENTER);
        p3.add(sp1, BorderLayout.SOUTH);

        p2.add(sclp1);
                
        p1.add(lp1);
        p1.add(l1);

    }

    public void setLabel() {
        // initial
        lp1 = Logo2img;
        l1 = new JLabel("Add New Books", JLabel.CENTER);
        l2 = new JLabel("ISBN Number    :");
        l3 = new JLabel("Book Name    :");
        l4 = new JLabel("Author Name    :");
        l5 = new JLabel("Category   :");
        l6 = new JLabel("Publish Date   :");
        l7 = new JLabel("Price  :");

        // set specific font here
        l1.setFont(font1);
        l2.setFont(font2);
        l3.setFont(font2);
        l4.setFont(font2);
        l5.setFont(font2);
        l6.setFont(font2);
        l7.setFont(font2);

        // set specific color here
        l1.setForeground(Color.pink);
        // l1.setBackground(Color.BLUE);
    }

    public class EmptyFieldException extends Exception {
        public EmptyFieldException(String message) {
            super(message);
        }
    }

    public void setButton() {
        // initial
        b1 = new JButton("Add");
        b2 = new JButton("Upload Image");
        b3 = new JButton("Preview");

        Dimension buttonSize = new Dimension(200, 30); // Adjust the dimensions as per your requirements
        b1.setPreferredSize(buttonSize);
        b2.setPreferredSize(buttonSize);

        // action listener, remove if not needed
        b1.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                String isbn = t1.getText().trim().replaceAll("-", "");
                String title = t2.getText().trim();
                String author = t3.getText().trim();
                int selection = cbb1.getSelectedIndex();
                String date = t5.getText().trim();
                String price = t6.getText().trim();
                // String imagePath = t6.getText().trim();

                try {
                    if (isbn.isEmpty() || title.isEmpty() || author.isEmpty() || date.isEmpty() || price.isEmpty()) {
                        throw new EmptyFieldException("Please fill in all the fields.");
                    }

                    // Check if ISBN is a pure number
                    if (!isbn.matches("\\d+")) {
                        throw new InvalidFormatException("ISBN number should be a pure number.");
                    }

                    if (!price.matches("\\d+(\\.\\d{1,2})?")) {
                        throw new InvalidFormatException("Price format should be RM ?X.XX");
                    }
                    
                    String record = isbn + " | " + title + " | " + author + " | " + CategoryList.elementAt(selection)
                            + " | " + date + " | RM " + price + "\n";
                    saveRecord(record);
                    t1.setText("");
                    t2.setText("");
                    t3.setText("");
                    t4.setText("");
                    t5.setText("");
                    t6.setText("");
                    model.addRow(new Object[] { isbn, title, author, CategoryList.elementAt(selection), date,
                            "RM " + price, b3 });
                } catch (EmptyFieldException | InvalidFormatException E1) {
                    errorMessage(E1);
                }
            }
        });

    }

    private void errorMessage(Exception e1) {
        JOptionPane.showMessageDialog(this, e1.getMessage(), "Error: EmptyFieldException", JOptionPane.ERROR_MESSAGE);
    }

    private void saveRecord(String record) {
        // Define the file path
        String filePath = "database/records.txt";

        try {
            // Open the file in append mode
            BufferedWriter writer = new BufferedWriter(new FileWriter(filePath, true));

            // Write the record to the file
            writer.write(record);
            writer.newLine();

            // Close the writer
            writer.close();

            JOptionPane.showMessageDialog(this, "Record added successfully.", "Success",
                    JOptionPane.INFORMATION_MESSAGE);
        } catch (IOException e) {
            e.printStackTrace();
            JOptionPane.showMessageDialog(this, "Error occured while saving the record. Please try again.",
                    "Unexpected Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    public void setComboBox() {
        cbb1 = new JComboBox<String>(CategoryList);
    }

    public void setTextField() {
        t1 = new JTextField("", 20);
        t2 = new JTextField("", 20);
        t3 = new JTextField("", 20);
        t4 = new JTextField("", 20);
        t5 = new JTextField("", 20);
        t6 = new JTextField("", 20);

        // if want to set not editable
        t1.setEditable(true);
        t2.setEditable(true);
        t3.setEditable(true);
        t4.setEditable(true);
        t5.setEditable(true);
        t6.setEditable(true);

        // if want to set horizontal center
        // t1.setHorizontalAlignment(JTextField.LEFT);

        t1.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                // Actions here
            }
        });
    }

    public void setMenu() {
        // Create the menu bar using the MenuCreator class
        JMenuBar menuBar = MenuCreator.createMenu(this);

        // Set the menu bar for the frame
        setJMenuBar(menuBar);
    }

    public void setTable() {
        // Create the table and scroll pane
        tb1 = new JTable();
        sclp1 = new JScrollPane(tb1);

        // Set table size
        tb1.setPreferredScrollableViewportSize(new Dimension(500, 300));
        tb1.setFillsViewportHeight(true);

        // Set table model
        model = new DefaultTableModel() {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false; // Disable cell editing
            }
        };
        tb1.setModel(model);

        tb1.getTableHeader().setReorderingAllowed(false);

        tb1.getTableHeader().setResizingAllowed(false);

        // Set table columns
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
            JOptionPane.showMessageDialog(this, "Error occurred while reading records from file. Please try again.",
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

    public void renderData() {

    }
}