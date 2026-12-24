/******************************************************************************

Group 12 Bookshop Management: Admin Application 

1) Ho Yi En         1211205578 
2) Ng Jia Sheng     1211205959 
3) Yew Xiong Wei    1211205424 
4) Tan Guan Shao    1211205341

MenuCreator.java -- Associative Inheritance, as all the frame require this one.

*******************************************************************************/

//Import javax swing
import javax.swing.JFrame;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.event.MenuEvent;
import javax.swing.event.MenuListener;

//These are action event unlocker.
import java.awt.event.ActionListener;
import java.awt.event.ActionEvent;

public class MenuCreator {
    public static JMenuBar createMenu(JFrame frame) {

        //initial
        JMenuBar menuBar = new JMenuBar();

        //Menu
        JMenu menu = new JMenu("HOME");
        JMenu menu2 = new JMenu("OPERATIONS");
        JMenu menu3 = new JMenu("VIEW");

        //Menu Item
        JMenuItem i1 = new JMenuItem("ADD BOOK");
        JMenuItem i2 = new JMenuItem("EDIT BOOK");
        JMenuItem i3 = new JMenuItem("SEARCH BOOK");
        JMenuItem i4 = new JMenuItem("DELETE BOOK");

        //Add panels
        menu2.add(i1);
        menu2.add(i2);
        menu2.add(i3);
        menu2.add(i4);
        menuBar.add(menu);
        menuBar.add(menu2);
        menuBar.add(menu3);

        menu.addMenuListener(new MenuListener() {
            @Override
            public void menuSelected(MenuEvent e) {
                // Check if the current page is the same as the target path
                if (!(frame.getClass().equals(MainApp.class))) {
                    new MainApp();
                    frame.dispose();
                }
            }

            @Override
            public void menuDeselected(MenuEvent e) {
            }

            @Override
            public void menuCanceled(MenuEvent e) {
            }
        });

        menu3.addMenuListener(new MenuListener() {
            @Override
            public void menuSelected(MenuEvent e) {
                // Check if the current page is the same as the target path
                if (!(frame.getClass().equals(View.class))) {
                    new View();
                    frame.dispose();
                }
            }

            @Override
            public void menuDeselected(MenuEvent e) {
            }

            @Override
            public void menuCanceled(MenuEvent e) {
            }
        });

        i1.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                // Check if the current page is the same as the target path
                if (!(frame.getClass().equals(Add.class))) {
                    new Add();
                    frame.dispose();
                }
            }
        });

        i2.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                // Check if the current page is the same as the target path
                if (!(frame.getClass().equals(Edit.class))) {
                    new Edit();
                    frame.dispose();
                }
            }
        });

        i3.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                // Check if the current page is the same as the target path
                if (!(frame.getClass().equals(Search.class))) {
                    new Search();
                    frame.dispose();
                }
            }
        });

        i4.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                // Check if the current page is the same as the target path
                if (!(frame.getClass().equals(Delete.class))) {
                    new Delete();
                    frame.dispose();
                }
            }
        });

        return menuBar;
    }
}
