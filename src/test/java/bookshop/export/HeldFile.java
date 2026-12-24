package bookshop.export;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

/** Windows only: a child PowerShell process that holds a file open with FileShare.None, as Excel does. */
public final class HeldFile implements AutoCloseable {

    private final Process child;

    private HeldFile(Process child) {
        this.child = child;
    }

    public static boolean available() {
        if (!System.getProperty("os.name", "").contains("Windows")) {
            return false;
        }
        try {
            Process p = new ProcessBuilder("powershell", "-NoProfile", "-Command", "exit 0").start();
            return p.waitFor() == 0;
        } catch (IOException e) {
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    /** Returns once the child really holds the file. Closing it kills the child. */
    public static HeldFile hold(Path file, Path readyMarker) throws IOException, InterruptedException {
        ProcessBuilder builder = new ProcessBuilder("powershell", "-NoProfile", "-Command",
                "$f=[IO.File]::Open($env:HELD_FILE,'Open','ReadWrite','None'); "
                + "New-Item $env:HELD_READY -ItemType File | Out-Null; Start-Sleep 60");
        builder.environment().putAll(Map.of("HELD_FILE", file.toString(), "HELD_READY", readyMarker.toString()));
        HeldFile held = new HeldFile(builder.start());
        long end = System.nanoTime() + 15_000_000_000L;
        while (!Files.exists(readyMarker)) {
            if (System.nanoTime() > end || !held.child.isAlive()) {
                held.close();
                throw new IOException("The helper process did not take the file");
            }
            Thread.sleep(20);
        }
        return held;
    }

    @Override
    public void close() throws InterruptedException {
        child.destroyForcibly();
        child.waitFor();
    }
}
