package com.graduation.collector.core;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public class TaskExecutor {
    private final Map<SourceType, DataSourceAdapter> adapters = new EnumMap<>(SourceType.class);
    private final JsonLinesResultWriter writer;

    public TaskExecutor(List<DataSourceAdapter> adapters, JsonLinesResultWriter writer) {
        for (DataSourceAdapter adapter : adapters) {
            if (this.adapters.put(adapter.type(), adapter) != null) {
                throw new IllegalArgumentException("Duplicate adapter: " + adapter.type());
            }
        }
        this.writer = writer;
    }

    public CollectionResult execute(long runId, SourceType type, String location) throws CollectionFailure {
        DataSourceAdapter adapter = adapters.get(type);
        if (adapter == null) {
            throw new CollectionFailure(FailureCode.EXECUTION_FAILED, "Unsupported source type: " + type);
        }
        List<Map<String, Object>> records = adapter.read(location);
        return new CollectionResult(records.size(), writer.write(runId, records));
    }
}
