package com.graduation.collector.web;

import com.graduation.collector.core.SourceType;
import com.graduation.collector.model.CollectionTask;
import com.graduation.collector.model.DataSourceRecord;
import com.graduation.collector.model.RunLog;
import com.graduation.collector.model.TaskRun;
import com.graduation.collector.service.CatalogService;
import com.graduation.collector.service.RunHistoryService;
import com.graduation.collector.service.TaskExecutionService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

@RestController
@RequestMapping("/api")
public class TaskController {
    private final CatalogService catalog;
    private final TaskExecutionService execution;
    private final RunHistoryService history;

    public TaskController(CatalogService catalog, TaskExecutionService execution, RunHistoryService history) {
        this.catalog = catalog;
        this.execution = execution;
        this.history = history;
    }

    public record CreateSourceRequest(
            @NotBlank @Size(max = 100) String name,
            @NotNull SourceType type,
            @NotBlank @Size(max = 2048) String location) {}

    public record CreateTaskRequest(
            @NotBlank @Size(max = 100) String name,
            @NotNull @Positive Long dataSourceId) {}

    @PostMapping("/data-sources")
    @ResponseStatus(HttpStatus.CREATED)
    public DataSourceRecord createSource(@Valid @RequestBody CreateSourceRequest request) {
        return catalog.createSource(request.name(), request.type(), request.location());
    }

    @GetMapping("/data-sources")
    public List<DataSourceRecord> listSources() {
        return catalog.listSources();
    }

    @PostMapping("/tasks")
    @ResponseStatus(HttpStatus.CREATED)
    public CollectionTask createTask(@Valid @RequestBody CreateTaskRequest request) {
        return catalog.createTask(request.name(), request.dataSourceId());
    }

    @GetMapping("/tasks")
    public List<CollectionTask> listTasks() {
        return catalog.listTasks();
    }

    @PostMapping("/tasks/{id}/runs")
    @ResponseStatus(HttpStatus.CREATED)
    public TaskRun runTask(@PathVariable long id) {
        return execution.run(id);
    }

    @GetMapping("/tasks/{id}/runs")
    public List<TaskRun> listRuns(@PathVariable long id) {
        catalog.getTask(id);
        return history.listRuns(id);
    }

    @GetMapping("/runs/{id}")
    public TaskRun getRun(@PathVariable long id) {
        return history.getRun(id);
    }

    @GetMapping("/runs/{id}/logs")
    public List<RunLog> getLogs(@PathVariable long id) {
        return history.getLogs(id);
    }

    @GetMapping(value = "/runs/{id}/result", produces = "application/x-ndjson")
    public Resource getResult(@PathVariable long id) {
        TaskRun run = history.getRun(id);
        if (!"SUCCESS".equals(run.status) || run.resultPath == null || !Files.isRegularFile(Path.of(run.resultPath))) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No result for run: " + id);
        }
        return new FileSystemResource(run.resultPath);
    }
}
