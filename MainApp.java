

// import awts

//This is for designing the border layout.
import java.awt.BorderLayout;

//This is for designing the box layout.
import javax.swing.BoxLayout;

//This is unlocking the custom colors.
import java.awt.Color;
import java.awt.Dimension;

//This is unlocking the font styles.
import java.awt.Font;

//This is unlocking the GRID Layout, specifically.
import java.awt.GridLayout;

//These are action event unlocker.
import java.awt.event.ActionListener;
import java.awt.event.ActionEvent;

//Swing essential components:
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.JLabel;
import javax.swing.JMenuBar;
import javax.swing.JButton;

//Swing not-essential components:
import javax.swing.ImageIcon;
import java.awt.Image;
import java.awt.Toolkit;

public class MainApp extends JFrame {
    private static MainApp instance; // Static variable to hold the instance of MainApp

    public static void main(String[] args) throws Exception {

        MainApp frame = new MainApp();
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
    }

    public static MainApp getInstance() {
        if (instance == null) {
            instance = new MainApp();
        }
        return instance;
    }

    // Font Style, comment that line if not needed
    Font font1 = new Font("Calibri", Font.BOLD + Font.ITALIC, 40);

    // Image Load, comment that line if not needed
    ImageIcon Logoicon = new ImageIcon(getClass().getResource("image/Logo Design.jpg"));
    Image Logo2Image = Logoicon.getImage().getScaledInstance(200, 200, Image.SCALE_SMOOTH);
    ImageIcon resizedLogoIcon = new ImageIcon(Logo2Image);
    JLabel Logo2img = new JLabel(resizedLogoIcon);
    Image icon = Toolkit.getDefaultToolkit().getImage("image/Iconlogo.png");

    // Essential Components
    private JPanel p1, p2, p3, sp1, sp2, sp3; // sp stands for sub-panel
    private JLabel l1, lp1; // lp stands for label-picture
    private JButton b1, b2, b3, b4, b5, b6;

    // Initial Constructor
    public MainApp() {
        // yes you need titles
        setTitle("Home | Bookshop Management System");

        // comment uneeded ones, adding panel should set in constructor as they must be
        // the last to add
        setLabel();
        setButton();
        setMenu();
        // No matter that, panel 100% should be last.
        setPanel();

        // add with borderlayout
        setLayout(new BorderLayout());
        add(p1, BorderLayout.CENTER);

        // The windows icon is set here
        setIconImage(icon);

        // Don't touch them
        setVisible(true);
        pack();
        setResizable(false); // Disable frame resizing
        setLocationRelativeTo(null);
    }

    public void setPanel() {
        // initial
        p1 = new JPanel();
        sp1 = new JPanel();
        sp2 = new JPanel();
        p2 = new JPanel(new GridLayout(2, 3)); // Set GridLayout with 2 rows and 3 columns
        sp3 = new JPanel();
        p3 = new JPanel();
        p1.setLayout(new BoxLayout(p1, BoxLayout.Y_AXIS));

        // add elements
        sp1.add(lp1);
        sp2.add(l1);

        sp3.add(b1);
        p2.add(sp3);
        sp3 = new JPanel();

        sp3.add(b2);
        p2.add(sp3);
        sp3 = new JPanel();

        sp3.add(b3);
        p2.add(sp3);
        sp3 = new JPanel();

        sp3.add(b4);
        p2.add(sp3);
        sp3 = new JPanel();

        sp3.add(b5);
        p2.add(sp3);
        sp3 = new JPanel();

        sp3.add(b6);
        p2.add(sp3);

        p3.add(p2);

        p1.add(sp1);
        p1.add(sp2);
        p1.add(p3);
    }

    public void setLabel() {
        // initial
        l1 = new JLabel("Welcome to the Bookshop Management System !", JLabel.CENTER);
        lp1 = (Logo2img);

        // set specific font here
        l1.setFont(font1);

        // set specific color here
        l1.setForeground(Color.pink);
    }

    public void setButton() {
        // initial
        b1 = new JButton("View All Books");
        b2 = new JButton("Add New Book");
        b3 = new JButton("Search Book");
        b4 = new JButton("Edit Book");
        b5 = new JButton("Delete Book");
        b6 = new JButton("Exit");

        Dimension buttonSize = new Dimension(200, 50); // Adjust the dimensions as per your requirements
        b1.setPreferredSize(buttonSize);
        b2.setPreferredSize(buttonSize);
        b3.setPreferredSize(buttonSize);
        b4.setPreferredSize(buttonSize);
        b5.setPreferredSize(buttonSize);
        b6.setPreferredSize(buttonSize);

        // action listener, remove if not needed
        b1.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                new View();
                setVisible(false);
            }
        });

        b2.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                new Add();
                setVisible(false);
            }
        });

        b3.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                new Search();
                setVisible(false);
            }
        });

        b4.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                new Edit();
                setVisible(false);
            }
        });

        b5.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                new Delete();
                setVisible(false);
            }
        });

        b6.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                dispose();
                System.exit(0);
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