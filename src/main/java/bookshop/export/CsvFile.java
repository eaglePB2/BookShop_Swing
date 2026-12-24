package bookshop.export;

import bookshop.model.Phone;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.AccessDeniedException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/** Excel-friendly CSV: UTF-8 with BOM, CRLF lines, formulas defused, saved without ever half-replacing a file. */
public final class CsvFile {

    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final String FORMULA_STARTS = "=+-@\t\r";

    private CsvFile() {
    }

    /** A text cell: a leading formula character gets an apostrophe, then quotes if the text needs them. */
    public static String cell(String text) {
        if (text == null) {
            return "";
        }
        return quote(!text.isEmpty() && FORMULA_STARTS.indexOf(text.charAt(0)) >= 0 ? "'" + text : text);
    }

    /** Like {@link #cell}, but a number in the stored form ({@code +60 123456789}) is written as it is. */
    public static String phoneCell(String text) {
        return text != null && Phone.parse(text).isPresent() ? text : cell(text);
    }

    private static String quote(String text) {
        boolean needed = text.contains(",") || text.contains("\"") || text.contains("\r") || text.contains("\n");
        return needed ? "\"" + text.replace("\"", "\"\"") + "\"" : text;
    }

    /** Money as plain digits with two decimals, for example {@code 1234.50}. */
    public static String money(BigDecimal amount) {
        return amount.setScale(2).toPlainString();
    }

    /** Local time on this PC, {@code yyyy-MM-dd HH:mm}. */
    public static String when(OffsetDateTime time) {
        return time.atZoneSameInstant(ZoneId.systemDefault()).format(WHEN);
    }

    public static String suggestedName(String kind, LocalDate today) {
        return kind + "-" + today + ".csv";
    }

    public static String withCsvExtension(String name) {
        return name.toLowerCase(Locale.ROOT).endsWith(".csv") ? name : name + ".csv";
    }

    /** Writes header and rows, replacing an existing file; see the 4-argument form. */
    public static int write(Path target, List<String> header, List<List<String>> rows) {
        return write(target, header, rows, true);
    }

    /**
     * Writes header and rows; returns the row count without the header. The old file stays whole on any failure.
     * With {@code replaceExisting} false, a file that is there at the end is never replaced.
     */
    public static int write(Path target, List<String> header, List<List<String>> rows, boolean replaceExisting) {
        StringBuilder text = new StringBuilder(String.join(",", header)).append("\r\n");
        rows.forEach(row -> text.append(String.join(",", row)).append("\r\n"));
        byte[] bytes = text.toString().getBytes(StandardCharsets.UTF_8);
        Path temp = null;
        try {
            Path dir = target.toAbsolutePath().getParent();
            temp = Files.createTempFile(dir, "bookshop", ".tmp");
            Files.write(temp, withBom(bytes));
            replace(temp, target, replaceExisting);
            return rows.size();
        } catch (IOException e) {
            deleteQuietly(temp, e);
            throw explain(e);
        } catch (RuntimeException e) {
            deleteQuietly(temp, e);
            throw e;
        }
    }

    private static byte[] withBom(byte[] bytes) {
        byte[] all = new byte[bytes.length + 3];
        all[0] = (byte) 0xEF;
        all[1] = (byte) 0xBB;
        all[2] = (byte) 0xBF;
        System.arraycopy(bytes, 0, all, 3, bytes.length);
        return all;
    }

    private static void replace(Path temp, Path target, boolean replaceExisting) throws IOException {
        if (!replaceExisting) {
            try {
                Files.move(temp, target);
            } catch (FileAlreadyExistsException e) {
                throw new CsvWriteException("A file with that name appeared in the meantime, so nothing was replaced. "
                        + "Export again to choose what to do.", e);
            }
            return;
        }
        try {
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static void deleteQuietly(Path temp, Exception failure) {
        if (temp == null) {
            return;
        }
        try {
            Files.deleteIfExists(temp);
        } catch (IOException e) {
            failure.addSuppressed(e);
        }
    }

    static CsvWriteException explain(IOException e) {
        String reason = e.getMessage() == null ? e.toString() : e.getMessage();
        boolean sharing = e instanceof FileSystemException f && f.getReason() != null
                && (f.getReason().contains("being used by another process")
                        || f.getReason().toLowerCase(Locale.ROOT).contains("sharing violation"));
        if (sharing) {
            return new CsvWriteException("The file is open in another program, probably Excel. "
                    + "Close it and try again.", e);
        }
        // Windows gives the same AccessDeniedException for a locked, a read-only and a protected file.
        if (e instanceof AccessDeniedException) {
            return new CsvWriteException("The file could not be replaced. It may be open in another program "
                    + "(such as Excel), marked read-only, or in a folder you are not allowed to write to.", e);
        }
        return new CsvWriteException("The file could not be saved: " + reason, e);
    }
}
