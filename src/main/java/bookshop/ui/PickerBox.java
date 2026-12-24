package bookshop.ui;

import java.awt.Dimension;
import java.awt.FlowLayout;
import java.util.List;
import java.util.Locale;
import java.util.Vector;
import java.util.function.Function;
import java.util.function.ToIntFunction;
import javax.swing.DefaultComboBoxModel;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JComboBox;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/** A drop-down plus a filter field: typing narrows the list to the labels that contain the text. */
final class PickerBox<T> extends JPanel {

    final JTextField filter = new JTextField(10);
    private final JComboBox<T> combo = new JComboBox<>();
    private final ToIntFunction<T> id;
    private final Function<T, String> label;
    private List<T> all = List.of();

    PickerBox(String name, ToIntFunction<T> id, Function<T, String> label) {
        super(new FlowLayout(FlowLayout.LEFT, 6, 0));
        this.id = id;
        this.label = label;
        filter.setName(name + "Filter");
        combo.setName(name + "Picker");
        combo.setPreferredSize(new Dimension(380, combo.getPreferredSize().height));
        DefaultListCellRenderer text = new DefaultListCellRenderer();
        combo.setRenderer((list, value, index, selected, focus) ->
                text.getListCellRendererComponent(list, value == null ? "" : label.apply(value), index, selected, focus));
        filter.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                refilter();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                refilter();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                refilter();
            }
        });
        add(filter);
        add(combo);
    }

    /** Replaces the list; the chosen item stays chosen (as its new version) if it is still there. */
    void setItems(List<T> items) {
        all = items;
        refilter();
    }

    T selected() {
        int index = combo.getSelectedIndex();
        return index < 0 ? null : combo.getItemAt(index);
    }

    Integer selectedId() {
        T chosen = selected();
        return chosen == null ? null : id.applyAsInt(chosen);
    }

    boolean has(int wanted) {
        return all.stream().anyMatch(item -> id.applyAsInt(item) == wanted);
    }

    /** Clears the filter and the choice. */
    void reset() {
        filter.setText("");
        combo.setSelectedIndex(-1);
    }

    private void refilter() {
        Integer keep = selectedId();
        String needle = filter.getText().strip().toLowerCase(Locale.ROOT);
        List<T> shown = all.stream().filter(item -> label.apply(item).toLowerCase(Locale.ROOT).contains(needle)).toList();
        combo.setModel(new DefaultComboBoxModel<>(new Vector<>(shown)));
        int index = -1;
        for (int i = 0; i < shown.size() && index < 0; i++) {
            index = keep != null && id.applyAsInt(shown.get(i)) == keep ? i : -1;
        }
        // Typing a filter picks the first match, so Add works without opening the list.
        combo.setSelectedIndex(index >= 0 || needle.isEmpty() || shown.isEmpty() ? index : 0);
    }
}
