/******************************************************************************

Group 12 Bookshop Management: Admin Application 

1) Ho Yi En         1211205578 
2) Ng Jia Sheng     1211205959 
3) Yew Xiong Wei    1211205424 
4) Tan Guan Shao    1211205341

Search.java -- Searching Files with 3 filters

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
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.awt.event.ActionEvent;

//Swing essential components:
import javax.swing.JFrame;
import javax.swing.JPanel;

import javax.swing.JLabel;
import javax.swing.JMenuBar;
import javax.swing.JOptionPane;
import javax.swing.JButton;
import javax.swing.JRadioButton;

import javax.swing.JTextField;

//Swing not-essential components:
import javax.swing.ImageIcon;
import javax.swing.ButtonGroup;

public class Search extends JFrame {

    private List<String> searchResults = new ArrayList<>();

    public static void main(String[] args) throws Exception {

        Search frame = new Search();
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

    }

    // Constant array, for JComboBox if needed
    String[] ComBoxContents1 = { "String1", "String2" };
    private int currentResultIndex;

    // Font Style, comment that line if not needed
    Font font1 = new Font("Calibri", Font.BOLD + Font.ITALIC, 40);
    Font font2 = new Font("Calibri", Font.BOLD, 15);

    // Image Load, comment that line if not needed
    ImageIcon Logoicon = new ImageIcon(getClass().getResource("image/search.png"));
    Image Logo2Image = Logoicon.getImage().getScaledInstance(100, 100, Image.SCALE_SMOOTH);
    ImageIcon resizedLogoIcon = new ImageIcon(Logo2Image);
    JLabel Logo2img = new JLabel(resizedLogoIcon);

    // Windows Icons
    Image icon = Toolkit.getDefaultToolkit().getImage("image/Iconlogo.png");

    // books Image
    ImageIcon booksicon = new ImageIcon(getClass().getResource("image/Logo Design.jpg"));
    Image bImage = booksicon.getImage().getScaledInstance(200, 200, Image.SCALE_SMOOTH);
    ImageIcon resizedbooksIcon = new ImageIcon(bImage);

    ButtonGroup BG = new ButtonGroup();

    // Essential Components
    private JPanel p1, p2, p3, sp1, sp2, sp3, ssp1, ssp2, ssp3, sssp1; //p stands for panel, ssp stands for sub-sub-panel, sp stands for sub-panel
    private JLabel l1, l2, l3, l4, l5, l6, l7, l8, l9, lp1; // lp stands for label-picture
    private JButton b1, b2, b3;
    private JRadioButton rb1, rb2, rb3; // only create RadioGroup in functions
    private JTextField t1, t2, t3, t4, t5, t7, t6;

    // Initial Constructor
    public Search() {
        // yes you need titles
        setTitle("Search Books | Bookshop Management System");

        // comment uneeded ones, adding panel should set in constructor as they must be
        // the last to add
        setLabel();
        setButton();
        setTextField();
        setMenu();
        setRadioButton();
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
                ssp2.add(t4);
                ssp2.add(l6);
                ssp2.add(t5);
                ssp2.add(l7);
                ssp2.add(t7);

                ssp1.setLayout(new GridBagLayout());

                GridBagConstraints gbc = new GridBagConstraints();
                gbc.gridx = 0;
                gbc.gridy = 0;
                gbc.anchor = GridBagConstraints.WEST;
                gbc.insets = new Insets(0, 0, 0, 10);
                ssp1.add(rb1, gbc);

                gbc.gridx = 1;
                ssp1.add(rb2, gbc);

                gbc.gridx = 2;
                ssp1.add(rb3, gbc);

                sp3.setLayout(new GridLayout(1, 1));
                sp3.add(ssp3, BorderLayout.NORTH);
                sp3.add(ssp3);

                sp2.setLayout(new FlowLayout(FlowLayout.LEFT));
                sp2.add(sssp1);

                sp1.setLayout(new GridBagLayout());
                sp1.add(l9, new GridBagConstraints(0, 0, 1, 1, 0, 0, GridBagConstraints.EAST,
                        GridBagConstraints.NONE, new Insets(0, 0, 0, 5), 0, 0));
                sp1.add(t6, new GridBagConstraints(1, 0, 1, 1, 1.0, 0, GridBagConstraints.CENTER,
                        GridBagConstraints.HORIZONTAL, new Insets(0, 0, 0, 0), 0, 0));
                sp1.add(ssp1, new GridBagConstraints(1, 1, 1, 1, 0, 0, GridBagConstraints.CENTER,
                        GridBagConstraints.NONE, new Insets(0, 0, 0, 0), 0, 0));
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
        l1 = new JLabel("Search Books", JLabel.CENTER);
        l2 = new JLabel("ISBN Number    :");
        l3 = new JLabel("Book Name    :");
        l4 = new JLabel("Author Name    :");
        l5 = new JLabel("Category    :");
        l6 = new JLabel("Publish Date   :");
        l7 = new JLabel("Price  :");
        l8 = new JLabel("Image  :");
        l9 = new JLabel("Search by ISBN Number :");

        // set specific font here
        l1.setFont(font1);
        l2.setFont(font2);
        l3.setFont(font2);
        l4.setFont(font2);
        l5.setFont(font2);
        l6.setFont(font2);
        l7.setFont(font2);
        l8.setFont(font2);
        l9.setFont(font2);

        // set specific color here
        l1.setForeground(Color.pink);
        // l1.setBackground(Color.BLUE);
    }

    public void setRadioButton() {
        // initial
        rb1 = new JRadioButton("ISBN Number");
        rb2 = new JRadioButton("Book Name");
        rb3 = new JRadioButton("Author Name");

        // Remove it if it doesn't need it

        rb1.setSelected(true);

        BG.add(rb1);
        BG.add(rb2);
        BG.add(rb3);

        // action listener, remove if not needed
        rb1.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                l9.setText("Search by ISBN Number:  ");
            }
        });
        rb2.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                l9.setText("Search by Book Name:  ");
            }
        });
        rb3.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                l9.setText("Search by Author Name:  ");
            }
        });

    }

    public void setButton() {
        // initial
        b1 = new JButton("Previous");
        b2 = new JButton("Next");
        b3 = new JButton("Search");

        Dimension buttonSize = new Dimension(200, 30); // Adjust the dimensions as per your requirements
        // b1.setPreferredSize(buttonSize);
        b1.setPreferredSize(buttonSize);
        b2.setPreferredSize(buttonSize);
        b3.setPreferredSize(buttonSize);

        b1.setVisible(false);
        b2.setVisible(false);

        b1.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                showPreviousResult(searchResults);
            }
        });

        b2.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                showNextResult(searchResults);
            }
        });

        // Assuming you have an ActionListener for the search button
        b3.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                List<String> records = new ArrayList<>();

                try (BufferedReader reader = new BufferedReader(new FileReader("database/records.txt"))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        records.add(line);
                    }
                } catch (IOException ex) {
                    ex.printStackTrace();
                    // Handle the exception appropriately
                }
                String keyword = t6.getText().trim();

                int index = -1;

                if (rb1.isSelected()) {
                    index = 0;
                } else if (rb2.isSelected()) {
                    index = 1;
                } else if (rb3.isSelected()) {
                    index = 2;
                }

                List<String> searchResults = new ArrayList<>();

                for (String record : records) {
                    String[] rowData = record.split(" \\| ");
                    if (rowData.length > index && rowData[index].equalsIgnoreCase(keyword)) {
                        searchResults.add(record);
                    }
                }

                displaySearchResults(searchResults, 0);
            }
        });

    }

    private void displaySearchResults(List<String> results, int index) {
        int totalResults = results.size();
        System.out.println(results);

        if (totalResults == 0) {
            JOptionPane.showMessageDialog(null, "No Results Found.", "Success", JOptionPane.INFORMATION_MESSAGE);
            b1.setVisible(false);
            b2.setVisible(false);
            t1.setText("");
            t2.setText("");
            t3.setText("");
            t4.setText("");
            t5.setText("");
            t7.setText("");
        } else if (totalResults == 1) {
            b1.setVisible(false);
            b2.setVisible(false);
            showResultAtIndex(0, results);
        } else {
            currentResultIndex = 0; // Initialize the current result index
            showResultAtIndex(currentResultIndex, results);
            b1.setVisible(true);
            b2.setVisible(true);
        }
        searchResults = results; // Update the searchResults with the new search results
    }

    private void showResultAtIndex(int index, List<String> results) {
        String result = results.get(index);
        String[] resultFields = result.split(" \\| ");
        t1.setText(resultFields[0]);
        t2.setText(resultFields[1]);
        t3.setText(resultFields[2]);
        t4.setText(resultFields[3]);
        t5.setText(resultFields[4]);
        t7.setText(resultFields[5]);
    }

    private void showNextResult(List<String> results) {
        currentResultIndex++;
        if (currentResultIndex >= results.size()) {
            currentResultIndex = 0; // Wrap around to the first result
        }
        showResultAtIndex(currentResultIndex, results);
    }

    private void showPreviousResult(List<String> results) {
        currentResultIndex--;
        if (currentResultIndex < 0) {
            currentResultIndex = results.size() - 1; // Wrap around to the last result
        }
        showResultAtIndex(currentResultIndex, results);
    }

    public void setTextField() {
        t1 = new JTextField("", 20);
        t2 = new JTextField("", 20);
        t3 = new JTextField("", 20);
        t4 = new JTextField("", 20);
        t5 = new JTextField("", 20);
        t7 = new JTextField("", 9);
        t6 = new JTextField("", 20);

        // if want to set not editable
        t1.setEditable(false);
        t2.setEditable(false);
        t3.setEditable(false);
        t4.setEditable(false);
        t5.setEditable(false);
        t7.setEditable(false);
        t6.setEditable(true);
        t1.setEditable(false);
        t2.setEditable(false);
        t3.setEditable(false);
        t4.setEditable(false);
        t5.setEditable(false);
        t7.setEditable(false);
        t1.setFocusable(false);
        t2.setFocusable(false);
        t3.setFocusable(false);
        t4.setFocusable(false);
        t5.setFocusable(false);
        t7.setFocusable(false);

    }

    public void setMenu() {
        // Create the menu bar using the MenuCreator class
        JMenuBar menuBar = MenuCreator.createMenu(this);

        // Set the menu bar for the frame
        setJMenuBar(menuBar);
    }

}