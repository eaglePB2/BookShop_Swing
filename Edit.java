/******************************************************************************

Group 12 Bookshop Management: Admin Application 

1) Ho Yi En         1211205578 
2) Ng Jia Sheng     1211205959 
3) Yew Xiong Wei    1211205424 
4) Tan Guan Shao    1211205341

Edit.java -- Edit the book by ISBN number

*******************************************************************************/

// import awts

//This is for designing the border layout.
import java.awt.BorderLayout;

//This is unlocking the custom colors.
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
//This is unlocking the font styles.
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
//This is unlocking the GRID Layout, specifically.
import java.awt.GridLayout;

import java.awt.Image;
import java.awt.Insets;
import java.awt.Toolkit;
//These are action event unlocker.
import java.awt.event.ActionListener;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.awt.event.ActionEvent;

//DecimalFormat, just in case if Lecturer asks for it.
import java.util.Vector;

//Swing essential components:
import javax.swing.JFrame;
import javax.swing.JPanel;

import javax.swing.JLabel;
import javax.swing.JMenuBar;
import javax.swing.JOptionPane;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JTextField;

//Swing not-essential components:
import javax.swing.ImageIcon;

public class Edit extends JFrame {

    public static void main(String[] args) throws Exception {

        Edit frame = new Edit();
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

    }

    // Constant array, for JComboBox if needed
    Vector<String> CategoryList = new Vector<>();

    // Font Style, comment that line if not needed
    Font font1 = new Font("Calibri", Font.BOLD + Font.ITALIC, 40);
    Font font2 = new Font("Calibri", Font.BOLD, 15);

    // Image Load, comment that line if not needed
    ImageIcon Logoicon = new ImageIcon(getClass().getResource("image/edit.png"));
    Image Logo2Image = Logoicon.getImage().getScaledInstance(100, 100, Image.SCALE_SMOOTH);
    ImageIcon resizedLogoIcon = new ImageIcon(Logo2Image);
    JLabel Logo2img = new JLabel(resizedLogoIcon);

    // Windows Icons
    Image icon = Toolkit.getDefaultToolkit().getImage("image/Iconlogo.png");

    // books Image
    ImageIcon booksicon = new ImageIcon(getClass().getResource("image/Logo Design.jpg"));
    Image bImage = booksicon.getImage().getScaledInstance(200, 200, Image.SCALE_SMOOTH);
    ImageIcon resizedbooksIcon = new ImageIcon(bImage);

    // Essential Components
    private JPanel p1, p2, p3, sp1, sp2, sp3, ssp1, ssp2, ssp3, sssp1; //p stands for panel, ssp stands for sub-sub-panel, sp stands for sub-panel
    private JLabel l1, l2, l3, l4, l5, l6, l7, l9, lp1; // lp stands for label-picture
    private JButton b1, b2, b3;
    private JComboBox<String> cbb1; // <String> is needed to override the warning
    private JTextField t1, t2, t3, t4, t5, t6, t8;

    // Initial Constructor
    public Edit() {
        // yes you need titles
        setTitle("Edit Books Details | Bookshop Management System");

        // read the categories from txt files.
        readCategories();
        // comment uneeded ones, adding panel should set in constructor as they must be
        // the last to add
        setLabel();
        setButton();
        setTextField();
        setMenu();
        setComboBox();
        // No matter that, panel 100% should be last.
        setPanel();

        // add with borderlayout
        add(p1, BorderLayout.NORTH); // <NORTH | WEST | CENTER | EAST | SOUTH>
        add(p2, BorderLayout.CENTER);
        add(p3, BorderLayout.SOUTH);

        // The frame size is fixed here.

 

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

    public class EmptyFieldException extends Exception {
        public EmptyFieldException(String message) {
            super(message);
        }
    }

    public class InvalidFormatException extends Exception {
        public InvalidFormatException(String message) {
            super(message);
        }
    }

    public class BookNotFoundException extends Exception {
        public BookNotFoundException(String message) {
            super(message);
        }
    }

    public class ISBNExistsException extends Exception {
        public ISBNExistsException(String message) {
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
                p2 = new JPanel();
                p3 = new JPanel();

                sp1 = new JPanel();
                sp2 = new JPanel();
                sp3 = new JPanel();

                ssp1 = new JPanel();
                ssp2 = new JPanel();
                ssp3 = new JPanel();

                sssp1 = new JPanel();
                
                sssp1.setLayout(new GridLayout(1, 1));
                sssp1.add(ssp2);

                // Layout for radio button
                ssp3.setLayout(new FlowLayout(FlowLayout.RIGHT));
                ssp3.add(b1);
                ssp3.add(b2);


                ssp2.setLayout(new GridLayout(7, 1));
                ssp2.add(l2);
                ssp2.add(t1);
                ssp2.add(l3);
                ssp2.add(t2);
                ssp2.add(l4);
                ssp2.add(t3);
                ssp2.add(l5);
                ssp2.add(cbb1);
                ssp2.add(l6);
                ssp2.add(t5);
                ssp2.add(l7);
                ssp2.add(t6);

                ssp1.setLayout(new GridBagLayout());

                sp3.setLayout(new GridLayout(1, 1));
                sp3.add(ssp3, BorderLayout.NORTH);
                sp3.add(ssp3);

                sp2.setLayout(new FlowLayout(FlowLayout.LEFT));
                sp2.add(sssp1);

                sp1.setLayout(new GridBagLayout());
                sp1.add(l9, new GridBagConstraints(0, 0, 1, 1, 0, 0, GridBagConstraints.EAST,
                        GridBagConstraints.NONE, new Insets(0, 0, 0, 5), 0, 0));
                sp1.add(t8, new GridBagConstraints(1, 0, 1, 1, 1.0, 0, GridBagConstraints.CENTER,
                        GridBagConstraints.HORIZONTAL, new Insets(0, 0, 0, 0), 0, 0));
                // sp1.add(ssp1, new GridBagConstraints(1, 1, 1, 1, 0, 0, GridBagConstraints.CENTER,
                //         GridBagConstraints.NONE, new Insets(0, 0, 0, 0), 0, 0));
                sp1.add(b3, new GridBagConstraints(1, 2, 1, 1, 1.0, 0, GridBagConstraints.CENTER,
                        GridBagConstraints.HORIZONTAL, new Insets(10, 0, 0, 0), 0, 0));

                p3.setLayout(new BorderLayout());
                p3.add(p2, BorderLayout.NORTH);
                p3.add(sp3, BorderLayout.CENTER);

                p2.setLayout(new GridLayout(1, 2));
                p2.add(sp1);
                p2.add(sp2);

                p1.add(lp1);// logo
                p1.add(l1);// title
    }

    public void setLabel() {
        // initial
        lp1 = Logo2img;
        l1 = new JLabel("Edit Books Details", JLabel.CENTER);
        l2 = new JLabel("ISBN Number            :");
        l3 = new JLabel("Book Name              :");
        l4 = new JLabel("Author Name            :");
        l5 = new JLabel("Category               :");
        l6 = new JLabel("Publish Date           :");
        l7 = new JLabel("Price                  :");
        l9 = new JLabel("Search by ISBN Number  :");

        // set specific font here
        l1.setFont(font1);
        l2.setFont(font2);
        l3.setFont(font2);
        l4.setFont(font2);
        l5.setFont(font2);
        l6.setFont(font2);
        l7.setFont(font2);
        l9.setFont(font2);

        // set specific color here
        l1.setForeground(Color.pink);
        // l1.setBackground(Color.BLUE);
    }

    public void setButton() {
        // initial
        b1 = new JButton("Save");
        b2 = new JButton("Clear");
        b3 = new JButton("Search");

        b1.setVisible(false);
        b2.setVisible(false);

        Dimension buttonSize = new Dimension(200, 30); // Adjust the dimensions as per your requirements
        b1.setPreferredSize(buttonSize);
        b2.setPreferredSize(buttonSize);
        b3.setPreferredSize(buttonSize);

        b2.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                t1.setText("");
                t2.setText("");
                t3.setText("");
                t4.setText("");
                t5.setText("");
                t6.setText("");
                b1.setVisible(false);
                b2.setVisible(false);
                t1.setEditable(false);
                t2.setEditable(false);
                t3.setEditable(false);
                t4.setEditable(false);
                t5.setEditable(false);
                t6.setEditable(false);
                t1.setFocusable(false);
                t2.setFocusable(false);
                t3.setFocusable(false);
                t4.setFocusable(false);
                t5.setFocusable(false);
                t6.setFocusable(false);
                cbb1.setEditable(false);
                cbb1.setFocusable(false);
                cbb1.setEnabled(false);
                cbb1.setToolTipText("");
                t8.setEditable(true);
            }
        });

        b3.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                String isbn = t8.getText();

                try {
                    // Check if ISBN field is empty
                    if (isbn.isEmpty()) {
                        throw new EmptyFieldException("ISBN number is not provided.");
                    }

                    // Check if ISBN is a pure number
                    if (!isbn.matches("\\d+")) {
                        throw new InvalidFormatException("ISBN number should be a pure number.");
                    }

                    boolean bookFound = false;
                    // Read data from file and add rows to the table
                    try (BufferedReader reader = new BufferedReader(new FileReader("database/records.txt"))) {
                        String line;
                        while ((line = reader.readLine()) != null) {
                            String[] rowData = line.split(" \\| ");

                            if (rowData.length >= 1 && rowData[0].trim().equals(isbn)) {
                                // Book found, perform desired actions
                                t1.setText(rowData[0]);
                                t2.setText(rowData[1]);
                                t3.setText(rowData[2]);
                                t4.setText(rowData[3]);
                                t5.setText(rowData[4]);
                                t6.setText(rowData[5]);
                                t2.setEditable(true);
                                t3.setEditable(true);
                                t4.setEditable(true);
                                t5.setEditable(true);
                                t6.setEditable(true);
                                t8.setEditable(false);
                                t2.setFocusable(true);
                                t3.setFocusable(true);
                                t4.setFocusable(true);
                                t5.setFocusable(true);
                                t6.setFocusable(true);
                                b1.setVisible(true);
                                b2.setVisible(true);
                                cbb1.setSelectedIndex(compareIndex(rowData[3]));
                                cbb1.setEnabled(true);
                                bookFound = true;
                                b2.setVisible(bookFound);
                                break;
                            }
                        }
                    } catch (IOException exx) {
                        exx.printStackTrace();
                        errorMsg(exx);
                    }

                    if (!bookFound) {
                        throw new BookNotFoundException("Book not found.");
                    }

                } catch (EmptyFieldException | InvalidFormatException | BookNotFoundException ex) {
                    errorMsg(ex);
                }
            }
        });

        b1.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                String isbn = t1.getText();
                String title = t2.getText();
                String author = t3.getText();
                int selection = cbb1.getSelectedIndex();
                String date = t5.getText();
                String price = t6.getText();

                try {
                    // Validate ISBN
                    if (!isbn.matches("^\\d+$")) {
                        throw new InvalidFormatException("ISBN number should be a pure number.");
                    }

                    // Check if ISBN already exists
                    if (checkISBNExists(isbn) && !isbn.equals(t8.getText())) {
                        throw new ISBNExistsException("ISBN number is duplicated.");
                    }

                    // Validate Price
                    if (!price.startsWith("RM ")) {
                        price = "RM " + price; // Add "RM " prefix if it's missing
                    }

                    String priceValue = price.replace("RM ", ""); // Remove "RM " prefix
                    if (!priceValue.matches("\\d+(\\.\\d{1,2})?")) {
                        throw new InvalidFormatException("Price format should be RM ?X.XX");
                    }
                } catch (ISBNExistsException | InvalidFormatException exx) {
                    errorMsg(exx);
                    return; // Stop further processing if validation fails
                }

                String record = isbn + " | " + title + " | " + author + " | " + CategoryList.elementAt(selection)
                        + " | " + date + " | " + price;

                try (BufferedReader reader = new BufferedReader(new FileReader("database/records.txt"));
                        BufferedWriter writer = new BufferedWriter(new FileWriter("database/records_temp.txt"))) {
                    String line;
                    boolean found = false;
                    while ((line = reader.readLine()) != null) {
                        String[] rowData = line.split(" \\| ");

                        if (rowData.length >= 1 && rowData[0].trim().equals(isbn)) {
                            // Write the updated record
                            writer.write(record);
                            writer.newLine();
                            found = true;
                        } else {
                            // Write the existing record
                            writer.write(line);
                            writer.newLine();
                        }
                    }

                    // Close the writer
                    writer.close();
                    reader.close();

                    if (!found) {
                        // ISBN not found, handle the exception appropriately
                        throw new BookNotFoundException("Book with ISBN " + isbn + " not found.");
                    }

                    // Delete the original file
                    File originalFile = new File("database/records.txt");
                    if (!originalFile.delete()) {
                        // Failed to delete the original file, handle the exception appropriately
                        throw new IOException("Failed to update the records.");
                    }

                    // Rename the temporary file to replace the original file
                    File tempFile = new File("database/records_temp.txt");
                    if (!tempFile.renameTo(originalFile)) {
                        // Failed to rename the file, handle the exception appropriately
                        throw new IOException("Failed to update the records.");
                    }

                    // Update the UI and display success message
                    t1.setText("");
                    t2.setText("");
                    t3.setText("");
                    t4.setText("");
                    t5.setText("");
                    t6.setText("");
                    t8.setText("");
                    b1.setVisible(false);
                    b2.setVisible(false);
                    t1.setEditable(false);
                    t2.setEditable(false);
                    t3.setEditable(false);
                    t4.setEditable(false);
                    t5.setEditable(false);
                    t6.setEditable(false);
                    t1.setFocusable(false);
                    t2.setFocusable(false);
                    t3.setFocusable(false);
                    t4.setFocusable(false);
                    t5.setFocusable(false);
                    t6.setFocusable(false);
                    cbb1.setEnabled(false);
                    cbb1.setFocusable(false);
                    t8.setEditable(true);

                    SuccessMsg();
                } catch (IOException ex) {
                    ex.printStackTrace();
                    // Handle the exception appropriately
                } catch (Edit.BookNotFoundException e1) {
                    errorMsg(e1);
                }
            }
        });

    }

    private void SuccessMsg() {
        JOptionPane.showMessageDialog(this, "Edited the data successful!", "Success", JOptionPane.INFORMATION_MESSAGE);
    }

    private boolean checkISBNExists(String isbn) {
        try (BufferedReader reader = new BufferedReader(new FileReader("database/records.txt"))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String[] rowData = line.split(" \\| ");

                if (rowData.length >= 1 && rowData[0].trim().equals(isbn)) {
                    return true; // ISBN already exists
                }
            }
        } catch (IOException e) {
            e.printStackTrace();
            // Handle any error that occurs while reading the file
        }

        return false; // ISBN doesn't exist
    }

    private int compareIndex(String data) {
        int counter = 0;
        for (String element : CategoryList) {
            if (element.equals(data)) {
                return counter;
            }
            counter += 1;
        }
        return -1;
    }

    private void errorMsg(Exception ex) {
        JOptionPane.showMessageDialog(this, ex.getMessage(), "You got an error!", JOptionPane.ERROR_MESSAGE);
    }

    public void setTextField() {
        t1 = new JTextField("", 20);
        t2 = new JTextField("", 20);
        t3 = new JTextField("", 20);
        t4 = new JTextField("", 20);
        t5 = new JTextField("", 20);
        t6 = new JTextField("", 9);
        t8 = new JTextField("", 20);

        // if want to set not editable
        t1.setEditable(false);
        t2.setEditable(false);
        t3.setEditable(false);
        t4.setEditable(false);
        t5.setEditable(false);
        t6.setEditable(false);
        t8.setEditable(true);

        t1.setFocusable(false);
        t1.setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
        t2.setFocusable(false);
        t2.setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
        t3.setFocusable(false);
        t3.setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
        t4.setFocusable(false);
        t4.setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
        t5.setFocusable(false);
        t5.setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
        t6.setFocusable(false);
        t6.setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
    }

    public void setComboBox() {
        cbb1 = new JComboBox<String>(CategoryList);
        cbb1.setEditable(false);
        cbb1.setEnabled(false);
        cbb1.setToolTipText("");
    }

    public void setMenu() {
        // Create the menu bar using the MenuCreator class
        JMenuBar menuBar = MenuCreator.createMenu(this);

        // Set the menu bar for the frame
        setJMenuBar(menuBar);
    }
}