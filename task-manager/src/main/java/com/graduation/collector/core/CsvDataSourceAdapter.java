package com.graduation.collector.core;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static java.nio.charset.StandardCharsets.UTF_8;

public class CsvDataSourceAdapter implements DataSourceAdapter {
    @Override
    public SourceType type() {
        return SourceType.CSV;
    }

    @Override
    public List<Map<String, Object>> read(String location) throws CollectionFailure {
        String text;
        try {
            text = Files.readString(Path.of(location), UTF_8);
        } catch (NoSuchFileException exception) {
            throw new CollectionFailure(FailureCode.MISSING_SOURCE, "CSV file not found: " + location, exception);
        } catch (IOException | InvalidPathException exception) {
            throw new CollectionFailure(FailureCode.READ_FAILED, "Could not read CSV: " + exception.getMessage(), exception);
        }
        return parse(text);
    }

    private List<Map<String, Object>> parse(String text) throws CollectionFailure {
        CsvReader reader = new CsvReader(text);
        if (!reader.hasRow()) {
            throw new CollectionFailure(FailureCode.BAD_FORMAT, "CSV is empty. A header row is required.");
        }
        List<String> headers = reader.readRow().stream().map(String::strip).toList();
        if (headers.stream().anyMatch(String::isEmpty) || new HashSet<>(headers).size() != headers.size()) {
            throw new CollectionFailure(FailureCode.BAD_FORMAT, "CSV headers must be nonempty and unique.");
        }

        List<Map<String, Object>> records = new ArrayList<>();
        while (reader.hasRow()) {
            List<String> fields = reader.readRow();
            if (fields.size() != headers.size()) {
                throw new CollectionFailure(FailureCode.BAD_FORMAT, "CSV record " + (records.size() + 2)
                        + " has " + fields.size() + " fields. Expected " + headers.size() + ".");
            }
            Map<String, Object> record = new LinkedHashMap<>();
            for (int column = 0; column < headers.size(); column++) {
                record.put(headers.get(column), fields.get(column));
            }
            records.add(record);
        }
        return records;
    }

    // The reader comes from the existing CSV prototype. It handles quoted fields,
    // escaped quotation marks, embedded newlines and an optional UTF-8 BOM.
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

        private List<String> readRow() throws CollectionFailure {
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

        private String readUnquotedField() throws CollectionFailure {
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

        private String readQuotedField() throws CollectionFailure {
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

        private CollectionFailure malformed(String message) {
            return new CollectionFailure(FailureCode.BAD_FORMAT, "CSV record " + recordNumber + ". " + message + ".");
        }
    }
}
