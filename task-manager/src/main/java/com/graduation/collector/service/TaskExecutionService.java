package com.graduation.collector.service;

import com.graduation.collector.core.CollectionFailure;
import com.graduation.collector.core.CollectionResult;
import com.graduation.collector.core.FailureCode;
import com.graduation.collector.core.SourceType;
import com.graduation.collector.core.TaskExecutor;
import com.graduation.collector.model.CollectionTask;
import com.graduation.collector.model.DataSourceRecord;
import com.graduation.collector.model.TaskRun;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

@Service
public class TaskExecutionService {
    private static final Logger logger = LoggerFactory.getLogger(TaskExecutionService.class);
    private final CatalogService catalog;
    private final RunHistoryService history;
    private final TaskExecutor executor;

    public TaskExecutionService(CatalogService catalog, RunHistoryService history, TaskExecutor executor) {
        this.catalog = catalog;
        this.history = history;
        this.executor = executor;
    }

    public TaskRun run(long taskId) {
        CollectionTask task = catalog.getTask(taskId);
        DataSourceRecord source = catalog.getSource(task.dataSourceId);
        TaskRun run = history.start(taskId, source.type);
        long started = System.nanoTime();

        // The collection itself does not hold a database transaction open.
        CollectionResult result;
        try {
            result = executor.execute(run.id, SourceType.valueOf(source.type), source.location);
        } catch (CollectionFailure failure) {
            return history.fail(run, failure.code(), failure.getMessage(), elapsed(started));
        } catch (RuntimeException exception) {
            logger.error("Unexpected collection error for run {}", run.id, exception);
            return history.fail(run, FailureCode.EXECUTION_FAILED, "Unexpected collection error.", elapsed(started));
        }

        return history.succeed(run, result, elapsed(started));
    }

    private long elapsed(long started) {
        return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started);
    }
}
