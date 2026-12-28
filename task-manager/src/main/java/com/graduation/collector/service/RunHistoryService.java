package com.graduation.collector.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.graduation.collector.core.CollectionResult;
import com.graduation.collector.core.FailureCode;
import com.graduation.collector.mapper.RunLogMapper;
import com.graduation.collector.mapper.TaskRunMapper;
import com.graduation.collector.model.RunLog;
import com.graduation.collector.model.TaskRun;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

@Service
public class RunHistoryService {
    private final TaskRunMapper runMapper;
    private final RunLogMapper logMapper;

    public RunHistoryService(TaskRunMapper runMapper, RunLogMapper logMapper) {
        this.runMapper = runMapper;
        this.logMapper = logMapper;
    }

    @Transactional
    public TaskRun start(long taskId, String sourceType) {
        TaskRun run = new TaskRun();
        run.taskId = taskId;
        run.triggerType = "MANUAL";
        run.status = "RUNNING";
        run.startedAt = LocalDateTime.now(ZoneOffset.UTC);
        run.rowCount = 0;
        runMapper.insert(run);
        log(run.id, "INFO", "START source_type=" + sourceType);
        return run;
    }

    @Transactional
    public TaskRun succeed(TaskRun run, CollectionResult result, long elapsedMillis) {
        run.status = "SUCCESS";
        run.rowCount = result.rowCount();
        run.resultPath = result.resultPath().toString();
        finish(run, elapsedMillis);
        log(run.id, "INFO", "SUCCESS rows=" + run.rowCount + " elapsed_ms=" + elapsedMillis
                + " result=" + run.resultPath);
        return run;
    }

    @Transactional
    public TaskRun fail(TaskRun run, FailureCode code, String message, long elapsedMillis) {
        run.status = "FAILED";
        run.errorCode = code.name();
        run.errorMessage = message.length() > 2000 ? message.substring(0, 2000) : message;
        finish(run, elapsedMillis);
        log(run.id, "ERROR", "FAILED code=" + run.errorCode + " elapsed_ms=" + elapsedMillis
                + " error=" + run.errorMessage);
        return run;
    }

    private void finish(TaskRun run, long elapsedMillis) {
        run.finishedAt = LocalDateTime.now(ZoneOffset.UTC);
        run.elapsedMillis = elapsedMillis;
        runMapper.updateById(run);
    }

    private void log(long runId, String level, String message) {
        RunLog log = new RunLog();
        log.runId = runId;
        log.level = level;
        log.loggedAt = LocalDateTime.now(ZoneOffset.UTC);
        log.message = message.replace('\r', ' ').replace('\n', ' ');
        logMapper.insert(log);
    }

    public List<TaskRun> listRuns(long taskId) {
        return runMapper.selectList(new QueryWrapper<TaskRun>().eq("task_id", taskId).orderByDesc("id"));
    }

    public TaskRun getRun(long id) {
        TaskRun run = runMapper.selectById(id);
        if (run == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Run not found: " + id);
        }
        return run;
    }

    public List<RunLog> getLogs(long runId) {
        getRun(runId);
        return logMapper.selectList(new QueryWrapper<RunLog>().eq("run_id", runId).orderByAsc("id"));
    }
}
