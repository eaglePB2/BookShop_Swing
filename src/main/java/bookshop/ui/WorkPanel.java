package bookshop.ui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.JPanel;

/**
 * What every tab shares: the way database work is run off the event thread, the busy count behind the
 * buttons, "only the newest load is shown", and telling the user which field is wrong.
 */
abstract class WorkPanel extends JPanel implements Reloadable {

    Prompts prompts = Prompts.DIALOGS;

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

    /** Tells the user which field is wrong and puts the cursor there. The typed values stay. */
    final void reject(String field, String message) {
        prompts.invalid(this, message);
        Component bad = byName(this, field);
        if (bad != null) {
            bad.requestFocusInWindow();
        }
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
