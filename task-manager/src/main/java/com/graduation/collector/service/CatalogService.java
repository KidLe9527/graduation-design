package com.graduation.collector.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.graduation.collector.core.SourceType;
import com.graduation.collector.mapper.CollectionTaskMapper;
import com.graduation.collector.mapper.DataSourceMapper;
import com.graduation.collector.model.CollectionTask;
import com.graduation.collector.model.DataSourceRecord;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

@Service
public class CatalogService {
    private final DataSourceMapper sourceMapper;
    private final CollectionTaskMapper taskMapper;

    public CatalogService(DataSourceMapper sourceMapper, CollectionTaskMapper taskMapper) {
        this.sourceMapper = sourceMapper;
        this.taskMapper = taskMapper;
    }

    public DataSourceRecord createSource(String name, SourceType type, String location) {
        DataSourceRecord source = new DataSourceRecord();
        source.name = name;
        source.type = type.name();
        source.location = location;
        source.createdAt = LocalDateTime.now(ZoneOffset.UTC);
        sourceMapper.insert(source);
        return source;
    }

    public List<DataSourceRecord> listSources() {
        return sourceMapper.selectList(new QueryWrapper<DataSourceRecord>().orderByAsc("id"));
    }

    public DataSourceRecord getSource(long id) {
        DataSourceRecord source = sourceMapper.selectById(id);
        if (source == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Data source not found: " + id);
        }
        return source;
    }

    public CollectionTask createTask(String name, long dataSourceId) {
        getSource(dataSourceId);
        CollectionTask task = new CollectionTask();
        task.name = name;
        task.dataSourceId = dataSourceId;
        task.createdAt = LocalDateTime.now(ZoneOffset.UTC);
        taskMapper.insert(task);
        return task;
    }

    public List<CollectionTask> listTasks() {
        return taskMapper.selectList(new QueryWrapper<CollectionTask>().orderByAsc("id"));
    }

    public CollectionTask getTask(long id) {
        CollectionTask task = taskMapper.selectById(id);
        if (task == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Task not found: " + id);
        }
        return task;
    }
}
