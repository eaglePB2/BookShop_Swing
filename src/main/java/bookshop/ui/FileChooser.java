package bookshop.ui;

import java.awt.Component;
import java.nio.file.Path;
import java.util.Optional;
import javax.swing.JFileChooser;
import javax.swing.filechooser.FileNameExtensionFilter;

/** Where to save a file. Tests swap this for one that does not open a dialog. Asking to replace is the caller's job. */
interface FileChooser {

    /** The file the user chose, or empty when they cancelled. A name Windows cannot hold throws InvalidPathException. */
    Optional<Path> save(Component parent, String suggestedName);

    FileChooser DIALOG = new FileChooser() {
        private Path lastFolder;

        @Override
        public Optional<Path> save(Component parent, String suggestedName) {
            JFileChooser chooser = new JFileChooser(lastFolder == null ? null : lastFolder.toFile());
            chooser.setDialogTitle("Export to CSV");
            chooser.setFileFilter(new FileNameExtensionFilter("CSV files (*.csv)", "csv"));
            chooser.setSelectedFile(new java.io.File(chooser.getCurrentDirectory(), suggestedName));
            if (chooser.showSaveDialog(parent) != JFileChooser.APPROVE_OPTION) {
                return Optional.empty();
            }
            Path chosen = chooser.getSelectedFile().toPath();
            lastFolder = chosen.toAbsolutePath().getParent();
            return Optional.of(chosen);
        }
    };
}
