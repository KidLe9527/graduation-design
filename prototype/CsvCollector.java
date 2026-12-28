import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Properties;

import static java.nio.charset.StandardCharsets.UTF_8;
import static java.nio.file.StandardCopyOption.ATOMIC_MOVE;
import static java.nio.file.StandardOpenOption.APPEND;
import static java.nio.file.StandardOpenOption.CREATE;

public class CsvCollector {
    private static final PrintStream OUT = new PrintStream(System.out, true, UTF_8);
    private static final PrintStream ERR = new PrintStream(System.err, true, UTF_8);
    private static final DateTimeFormatter RUN_TIMESTAMP = DateTimeFormatter.ofPattern("uuuu-MM-dd_HH-mm");

    public static void main(String[] args) {
        try {
            TaskConfig task = readTask(args);
            if (!execute(task)) {
                System.exit(1);
            }
        } catch (IOException | IllegalArgumentException exception) {
            ERR.println("Could not start or record the task: " + exception.getMessage());
            System.exit(2);
        }
    }

    private static TaskConfig readTask(String[] args) throws IOException {
        if (args.length == 2 && args[0].equals("--source") && !args[1].isBlank()) {
            Path source = Path.of(args[1]).toAbsolutePath().normalize();
            return new TaskConfig("Import CSV", source);
        }
        if (args.length == 1 && !args[0].startsWith("--")) {
            return TaskConfig.load(Path.of(args[0]));
        }
        throw new IllegalArgumentException(
                "Usage: java CsvCollector.java --source <file.csv> | java CsvCollector.java <task.properties>");
    }

    private static boolean execute(TaskConfig task) throws IOException {
        LocalDateTime startedAt = LocalDateTime.now();
        Path runDirectory = createRunDirectory(startedAt.toLocalDate());
        String logName = RUN_TIMESTAMP.format(startedAt) + "-" + runDirectory.getFileName() + ".log";
        Path logFile = runDirectory.resolve(logName);
        Path result = runDirectory.resolve("result.csv");
        long started = System.nanoTime();

        OUT.println("Run directory: " + runDirectory);
        log(logFile, "START", "task=" + task.name() + " source=" + task.source());

        int rows;
        try {
            String csv = Files.readString(task.source(), UTF_8);
            rows = countRecords(csv);
            saveResult(result, csv);
        } catch (IOException exception) {
            log(logFile, "FAILED", "elapsed_ms=" + elapsedMilliseconds(started)
                    + " error=" + exception.getClass().getSimpleName() + ": " + exception.getMessage());
            ERR.println("FAILED. See " + logFile);
            return false;
        }

        log(logFile, "SUCCESS", "rows=" + rows + " elapsed_ms=" + elapsedMilliseconds(started)
                + " result=" + result.getFileName());
        OUT.println("SUCCESS. Collected " + rows + " data rows.");
        OUT.println("Log file: " + logFile);
        return true;
    }

    private static Path createRunDirectory(LocalDate date) throws IOException {
        Path dayDirectory = Files.createDirectories(Path.of("runs", date.toString()).toAbsolutePath());
        long sequence;
        try (var entries = Files.list(dayDirectory)) {
            sequence = entries.map(Path::getFileName)
                    .map(Path::toString)
                    .filter(name -> name.matches("[1-9][0-9]{0,17}"))
                    .mapToLong(Long::parseLong)
                    .max()
                    .orElse(0) + 1;
        }
        while (true) {
            try {
                return Files.createDirectory(dayDirectory.resolve(Long.toString(sequence)));
            } catch (FileAlreadyExistsException exception) {
                // Another process claimed this number first.
                sequence++;
            }
        }
    }

    private static int countRecords(String text) throws IOException {
        CsvReader reader = new CsvReader(text);
        if (!reader.hasRow()) {
            throw new IOException("CSV is empty. A header row is required.");
        }
        List<String> header = reader.readRow();
        List<String> names = header.stream().map(String::strip).toList();
        if (names.stream().anyMatch(String::isEmpty) || new HashSet<>(names).size() != names.size()) {
            throw new IOException("CSV headers must be nonempty and unique.");
        }

        int rows = 0;
        while (reader.hasRow()) {
            List<String> row = reader.readRow();
            if (row.size() != header.size()) {
                throw new IOException("CSV record " + (rows + 2) + " has " + row.size()
                        + " fields. Expected " + header.size() + ".");
            }
            rows++;
        }
        return rows;
    }

    private static void saveResult(Path result, String csv) throws IOException {
        Path staging = result.resolveSibling("result.csv.tmp");
        try {
            Files.writeString(staging, csv, UTF_8);
            try {
                Files.move(staging, result, ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(staging, result);
            }
        } finally {
            Files.deleteIfExists(staging);
        }
    }

    private static void log(Path log, String status, String message) throws IOException {
        String oneLine = message.replace('\r', ' ').replace('\n', ' ');
        Files.writeString(log, Instant.now() + " " + status + " " + oneLine + System.lineSeparator(),
                UTF_8, CREATE, APPEND);
    }

    private static long elapsedMilliseconds(long started) {
        return (System.nanoTime() - started) / 1_000_000;
    }

    private record TaskConfig(String name, Path source) {
        private static TaskConfig load(Path configFile) throws IOException {
            Properties properties = new Properties();
            try (var reader = Files.newBufferedReader(configFile, UTF_8)) {
                properties.load(reader);
            }
            Path directory = configFile.toAbsolutePath().normalize().getParent();
            String name = required(properties, "task.name");
            Path source = directory.resolve(required(properties, "csv.path")).normalize();
            return new TaskConfig(name, source);
        }

        private static String required(Properties properties, String key) {
            String value = properties.getProperty(key, "").strip();
            if (value.isEmpty()) {
                throw new IllegalArgumentException("Missing task configuration: " + key);
            }
            return value;
        }
    }

    private static final class CsvReader {
        private final String text;
        private int offset;
        private int recordNumber = 1;

        private CsvReader(String text) {
            this.text = text;
            offset = text.startsWith("\uFEFF") ? 1 : 0;
        }

        private boolean hasRow() {
            return offset < text.length();
        }

        private List<String> readRow() throws IOException {
            List<String> fields = new ArrayList<>();
            do {
                fields.add(consume('"') ? readQuotedField() : readUnquotedField());
            } while (consume(','));

            if (consume('\r')) {
                consume('\n');
            } else if (hasRow() && !consume('\n')) {
                throw malformed("Expected a comma or end of record after a quoted field");
            }
            recordNumber++;
            return fields;
        }

        private String readUnquotedField() throws IOException {
            int start = offset;
            while (hasRow()) {
                char current = text.charAt(offset);
                if (current == ',' || current == '\r' || current == '\n') {
                    break;
                }
                if (current == '"') {
                    throw malformed("Unexpected quote in an unquoted field");
                }
                offset++;
            }
            return text.substring(start, offset);
        }

        private String readQuotedField() throws IOException {
            StringBuilder field = new StringBuilder();
            while (hasRow()) {
                char current = text.charAt(offset++);
                if (current == '"' && !consume('"')) {
                    return field.toString();
                }
                field.append(current);
            }
            throw malformed("Unclosed quoted field");
        }

        private boolean consume(char expected) {
            if (hasRow() && text.charAt(offset) == expected) {
                offset++;
                return true;
            }
            return false;
        }

        private IOException malformed(String message) {
            return new IOException("CSV record " + recordNumber + ". " + message + ".");
        }
    }
}
