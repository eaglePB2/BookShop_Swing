package bookshop.ui;

import java.awt.Component;
import java.util.ArrayList;
import java.util.List;

/** Records what the panel would have shown and answers every question with {@code answer}. */
final class FakePrompts implements Prompts {

    final List<String> questions = new ArrayList<>();
    final List<String> problems = new ArrayList<>();
    final List<String> infos = new ArrayList<>();
    final List<Throwable> errors = new ArrayList<>();
    boolean answer = true;
    /** Runs when a question is asked, so a test can look at the panel at that moment. */
    Runnable onQuestion = () -> { };

    @Override
    public boolean confirm(Component parent, String message) {
        questions.add(message);
        onQuestion.run();
        return answer;
    }

    @Override
    public void invalid(Component parent, String message) {
        problems.add(message);
    }

    @Override
    public void info(Component parent, String message) {
        infos.add(message);
    }

    @Override
    public void error(Component parent, Throwable error) {
        errors.add(error);
    }
}
