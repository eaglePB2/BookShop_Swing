package bookshop.db;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;

/** Connection settings, read from .env. */
public record Settings(String url, String user, String password) {

    private static final String ADDRESS = "jdbc:postgresql://127.0.0.1:5540/";

    /** Characters that Docker Compose and this class are sure to read the same way. */
    private static final Pattern PLAIN = Pattern.compile("[A-Za-z0-9._~@=,:!-]*");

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

    static Settings read(Path file) throws IOException {
        Map<String, String> env = lines(file);
        String password = value(env, "POSTGRES_PASSWORD", file);
        if (password.isEmpty()) {
            throw new IOException("POSTGRES_PASSWORD is missing in " + file.toAbsolutePath());
        }
        String database = value(env, "POSTGRES_DB", file);
        String user = value(env, "POSTGRES_USER", file);
        // Empty means the default, as in compose.yaml.
        return new Settings(ADDRESS + (database.isEmpty() ? "bookshop" : database),
                user.isEmpty() ? "bookshop" : user, password);
    }

    /** KEY=VALUE lines taken literally: no quotes, escapes or variables. */
    private static Map<String, String> lines(Path file) throws IOException {
        Map<String, String> env = new HashMap<>();
        String text = Files.readString(file, StandardCharsets.UTF_8).replace("\uFEFF", "");
        for (String line : text.lines().map(String::strip).toList()) {
            int equals = line.indexOf('=');
            if (equals > 0 && !line.startsWith("#")) {
                env.put(line.substring(0, equals).strip(), line.substring(equals + 1));
            }
        }
        return env;
    }

    private static String value(Map<String, String> env, String key, Path file) throws IOException {
        String value = env.getOrDefault(key, "");
        if (!PLAIN.matcher(value).matches()) {
            throw new IOException(key + " in " + file.toAbsolutePath()
                    + " has a character that is not allowed. Use only letters, digits and . _ - ~ @ = , : !");
        }
        return value;
    }
}
