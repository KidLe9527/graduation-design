package com.graduation.collector.core;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static java.nio.charset.StandardCharsets.UTF_8;
import static java.nio.file.StandardCopyOption.ATOMIC_MOVE;

public class JsonLinesResultWriter {
    private final Path resultRoot;
    private final ObjectMapper mapper;

    public JsonLinesResultWriter(Path resultRoot, ObjectMapper mapper) {
        this.resultRoot = resultRoot.toAbsolutePath().normalize();
        this.mapper = mapper;
    }

    public Path write(long runId, List<Map<String, Object>> records) throws CollectionFailure {
        Path directory = resultRoot.resolve(Long.toString(runId));
        Path result = directory.resolve("result.jsonl");
        try {
            Files.createDirectories(directory);
            Path staging = Files.createTempFile(directory, "result-", ".tmp");
            try {
                try (var writer = Files.newBufferedWriter(staging, UTF_8)) {
                    for (Map<String, Object> record : records) {
                        writer.write(mapper.writeValueAsString(record));
                        writer.newLine();
                    }
                }
                try {
                    Files.move(staging, result, ATOMIC_MOVE);
                } catch (AtomicMoveNotSupportedException exception) {
                    Files.move(staging, result);
                }
            } finally {
                Files.deleteIfExists(staging);
            }
            return result;
        } catch (IOException exception) {
            throw new CollectionFailure(FailureCode.WRITE_FAILED, "Could not save result: " + exception.getMessage(), exception);
        }
    }
}
