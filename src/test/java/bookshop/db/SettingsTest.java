package bookshop.db;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SettingsTest {

    @TempDir
    private Path folder;

    @Test
    void readsPlainValuesLiterally() throws IOException {
        Settings settings = Settings.read(env("\uFEFF# comment\nPOSTGRES_DB=\nPOSTGRES_PASSWORD=Ab1._-~@=,:!\n"));

        assertEquals("Ab1._-~@=,:!", settings.password());
        assertEquals("bookshop", settings.user());
        assertTrue(settings.url().endsWith("/bookshop"), settings.url());
    }

    @ParameterizedTest
    @ValueSource(strings = {"se\\cret", "se$cret", "\"secret\"", "'secret'", "secret #note"})
    void refusesValuesComposeCouldReadDifferently(String value) throws IOException {
        Path file = env("POSTGRES_PASSWORD=" + value + "\n");

        IOException error = assertThrows(IOException.class, () -> Settings.read(file));

        assertTrue(error.getMessage().startsWith("POSTGRES_PASSWORD "), error.getMessage());
        assertFalse(error.getMessage().contains(value));
        assertFalse(error.getMessage().contains("cret"));
    }

    private Path env(String text) throws IOException {
        return Files.writeString(folder.resolve("test.env"), text, StandardCharsets.UTF_8);
    }
}
