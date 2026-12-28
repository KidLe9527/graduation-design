package com.graduation.collector.core;

import java.util.List;
import java.util.Map;

public interface DataSourceAdapter {
    SourceType type();

    // Each map represents one record, from field name to field value.
    List<Map<String, Object>> read(String location) throws CollectionFailure;
}
