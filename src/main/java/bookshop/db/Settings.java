package bookshop.db;

import java.io.IOException;
import java.io.Reader;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Connection settings, read from .env. */
public record Settings(String url, String user, String password) {

    private static final String ADDRESS = "jdbc:postgresql://127.0.0.1:5540/";

    /** Looks for .env above the running jar or classes first, then in the working folder. */
    public static Settings load() throws IOException {
        // target/bookshop.jar and target/classes both sit two levels below the project folder.
        Path project = codeLocation().resolve("../..").normalize();
        for (Path folder : new Path[] {project, Path.of("")}) {
            Path file = folder.resolve(".env");
            if (Files.isRegularFile(file)) {
                return read(file);
            }
        }
        throw new IOException("No .env file found. Copy .env.example to .env and set a password.");
    }

    private static Path codeLocation() throws IOException {
        try {
            return Path.of(Settings.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        } catch (URISyntaxException e) {
            throw new IOException("Cannot locate the application folder.", e);
        }
    }

    private static Settings read(Path file) throws IOException {
        Properties env = new Properties();
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            env.load(reader);
        }
        String password = env.getProperty("POSTGRES_PASSWORD", "").strip();
        if (password.isEmpty()) {
            throw new IOException("POSTGRES_PASSWORD is missing in " + file.toAbsolutePath());
        }
        return new Settings(ADDRESS + env.getProperty("POSTGRES_DB", "bookshop").strip(),
                env.getProperty("POSTGRES_USER", "bookshop").strip(), password);
    }
}
