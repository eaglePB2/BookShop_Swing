/******************************************************************************

Group 12 Bookshop Management: Admin Application 

1) Ho Yi En         1211205578 
2) Ng Jia Sheng     1211205959 
3) Yew Xiong Wei    1211205424 
4) Tan Guan Shao    1211205341

Delete.java -- Delete the book by ISBN number (with confirmation!!!!!1)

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
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.awt.event.ActionEvent;

//DecimalFormat, just in case if Lecturer asks for it.
import java.util.ArrayList;
import java.util.List;

//Swing essential components:
import javax.swing.JFrame;
import javax.swing.JPanel;

import javax.swing.JLabel;
import javax.swing.JMenuBar;
import javax.swing.JOptionPane;
import javax.swing.JButton;
import javax.swing.JTextField;

//Swing not-essential components:
import javax.swing.ImageIcon;

public class Delete extends JFrame {

    public static void main(String[] args) throws Exception {

        Delete frame = new Delete();
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

    }

    // Constant array, for JComboBox if needed
    String[] ComBoxContents1 = { "String1", "String2" };

    // Font Style, comment that line if not needed
    Font font1 = new Font("Calibri", Font.BOLD + Font.ITALIC, 40);
    Font font2 = new Font("Calibri", Font.BOLD, 15);

    // Image Load, comment that line if not needed
    ImageIcon Logoicon = new ImageIcon(getClass().getResource("image/delete.png"));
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
    private JPanel p1, p2, p3, sp1, sp2, sp3, ssp1, ssp2, ssp3, sssp1; //p stands for panel, ssp stands for sub-sub-panel, sp stands for sub-panel                                                                 // sub-panel
    private JLabel l1, l2, l3, l4, l5, l6, l7, l9, lp1; // lp stands for label-picture
    private JButton b2, b3;
    private JTextField t1, t2, t3, t4, t5, t6, t7;

    // Initial Constructor
    public Delete() {
        // yes you need titles
        setTitle("Delete Books | Bookshop Management System");

        // comment uneeded ones, adding panel should set in constructor as they must be
        // the last to add
        setLabel();
        setButton();
        setTextField();
        setMenu();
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
                // ssp3.add(b1);
                ssp3.add(b2);


                ssp2.setLayout(new GridLayout(7, 1));
                ssp2.add(l2);
                ssp2.add(t1);
                ssp2.add(l3);
                ssp2.add(t2);
                ssp2.add(l4);
                ssp2.add(t3);
                ssp2.add(l5);
                ssp2.add(t4);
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
                sp1.add(t7, new GridBagConstraints(1, 0, 1, 1, 1.0, 0, GridBagConstraints.CENTER,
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
        l1 = new JLabel("Delete Books", JLabel.CENTER);
        l2 = new JLabel("ISBN Number    :");
        l3 = new JLabel("Book Name    :");
        l4 = new JLabel("Author Name    :");
        l5 = new JLabel("Category    :");
        l6 = new JLabel("Publish Date   :");
        l7 = new JLabel("Price  :");
        l9 = new JLabel("Search by ISBN Number :");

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
        // b1 = new JButton("");
        b2 = new JButton("Delete");
        b3 = new JButton("Search");
        b2.setVisible(false);

        Dimension buttonSize = new Dimension(200, 30); // Adjust the dimensions as per your requirements
        // b1.setPreferredSize(buttonSize);
        b2.setPreferredSize(buttonSize);
        b3.setPreferredSize(buttonSize);

        b3.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                String isbn = t7.getText();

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

        b2.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                int confirm = JOptionPane.showConfirmDialog(null, "Are you sure you want to delete the record?",
                        "Confirmation", JOptionPane.YES_NO_OPTION);
                if (confirm == JOptionPane.YES_OPTION) {
                    // User confirmed the deletion
                    try {

                        // Find and remove the record
                        String isbnToDelete = t7.getText();

                        BufferedReader reader = new BufferedReader(new FileReader("database/records.txt"));
                        List<String> lines = new ArrayList<>();
                        String line;

                        // Read all lines and exclude the line to be deleted
                        while ((line = reader.readLine()) != null) {
                            String[] rowData = line.split(" \\| ");

                            if (rowData.length >= 1 && rowData[0].trim().equals(isbnToDelete)) {
                                continue;
                            }

                            lines.add(line);
                        }
                        reader.close();

                        // Rewrite the file with the remaining lines
                        try (BufferedWriter writer = new BufferedWriter(new FileWriter("database/records.txt"))) {
                            for (String updatedLine : lines) {
                                writer.write(updatedLine);
                                writer.newLine();
                            }
                            JOptionPane.showMessageDialog(null, "Record deleted successfully.", "Success",
                                    JOptionPane.INFORMATION_MESSAGE);
                            t1.setText("");
                            t2.setText("");
                            t3.setText("");
                            t4.setText("");
                            t5.setText("");
                            t6.setText("");
                            t7.setText("");
                        }
                    } catch (IOException ex) {
                        errorMsg(ex);
                    } finally {
                        b2.setVisible(false);
                    }
                }
            }
        });

    }

    public void errorMsg(Exception ex) {
        JOptionPane.showMessageDialog(this, ex.getMessage(), "You got an error!", JOptionPane.ERROR_MESSAGE);
    }

    public void setTextField() {
        t1 = new JTextField("", 20);
        t2 = new JTextField("", 20);
        t3 = new JTextField("", 20);
        t4 = new JTextField("", 20);
        t5 = new JTextField("", 20);
        t6 = new JTextField("", 20);
        t7 = new JTextField("", 20);

        // if want to set not editable
        t1.setEditable(false);
        t2.setEditable(false);
        t3.setEditable(false);
        t4.setEditable(false);
        t5.setEditable(false);
        t6.setEditable(false);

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
}