package bookshop.ui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JTextArea;

/**
 * What every tab shares: the way database work is run off the event thread, the busy count behind the
 * buttons, "only the newest load is shown", and telling the user which field is wrong.
 */
abstract class WorkPanel extends JPanel implements Reloadable {

    Prompts prompts = Prompts.DIALOGS;

    private final FieldMessage message = new FieldMessage();
    private JTextArea firstSpot;

    /** Counts loads started; only the newest answer is shown. Event thread only. */
    private int loadSeq;
    /** Work started and not yet finished; the panel is busy while it is above 0. Event thread only. */
    private int inFlight;

    WorkPanel() {
        super(new BorderLayout(0, 8));
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
    }

    /** Enables and disables the buttons for the current busy state. */
    abstract void updateButtons();

    /** Called on the event thread before any piece of work starts. */
    void beforeWork() {
    }

    /** Called on the event thread when any piece of work has ended, shown or not. Tests use it to know when. */
    void workFinished() {
    }

    final boolean idle() {
        return inFlight == 0;
    }

    final <V> void run(Callable<V> work, Consumer<V> onSuccess) {
        run(work, onSuccess, error -> prompts.error(this, error));
    }

    final <V> void run(Callable<V> work, Consumer<V> onSuccess, Consumer<Throwable> onFailure) {
        beforeWork();
        begin();
        Background.run(work, value -> settle(() -> onSuccess.accept(value)),
                error -> settle(() -> onFailure.accept(error)));
    }

    /** A load whose answer, or failure, is dropped when a newer load has been started since. */
    final <V> void newest(Callable<V> work, Consumer<V> show, Consumer<Throwable> failed) {
        int mine = ++loadSeq;
        run(work, value -> {
            if (mine == loadSeq) {
                show.accept(value);
            }
        }, error -> {
            if (mine == loadSeq) {
                failed.accept(error);
            }
        });
    }

    /** Starts a piece of work that is not run by {@link #run}; every way out of it must call {@link #end}. */
    final void begin() {
        inFlight++;
        updateButtons();
    }

    final void end() {
        inFlight--;
        finished();
    }

    private void settle(Runnable report) {
        inFlight--;
        try {
            report.run();
        } finally {
            finished();
        }
    }

    private void finished() {
        updateButtons();
        workFinished();
    }

    /**
     * Tells the user which field is wrong, on the page: the message in {@link #spotFor}'s spot, a red line on the
     * box, the cursor there. The typed values stay. It replaces an earlier message of this tab.
     */
    final void reject(String field, String text) {
        Component bad = byName(this, field);
        message.show(bad instanceof JComponent box ? box : null, spotFor(field), text);
        if (bad != null) {
            bad.requestFocusInWindow();
        }
    }

    /** Makes the place for the message, in the layout where the panel wants it. The first one made is the default. */
    final JTextArea messageSpot(String name, int left, int lines) {
        JTextArea spot = FieldMessage.spot(name, left, lines);
        if (firstSpot == null) {
            firstSpot = spot;
        }
        return spot;
    }

    /** Where the message about this field is written; a panel with several spots says which. */
    JTextArea spotFor(String field) {
        return firstSpot;
    }

    /** The user has moved on (a try got past the check, the form was left): the message goes. */
    final void clearMessage() {
        message.clear();
    }

    /** Like {@link #clearMessage}, but only when the message is the one in this spot. */
    final void clearMessageIn(JTextArea spot) {
        message.clearIn(spot);
    }

    /** Runs a load's changes to boxes, which are not the user's and must not remove a message. */
    final void quietly(Runnable load) {
        message.quietly(load);
    }

    static Component byName(Container root, String name) {
        for (Component child : root.getComponents()) {
            if (name.equals(child.getName())) {
                return child;
            }
            if (child instanceof Container inner && byName(inner, name) instanceof Component found) {
                return found;
            }
        }
        return null;
    }
}
