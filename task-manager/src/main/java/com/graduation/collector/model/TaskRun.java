package com.graduation.collector.model;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

@TableName("task_run")
public class TaskRun {
    @TableId(type = IdType.AUTO)
    public Long id;
    public Long taskId;
    public String triggerType;
    public String status;
    public LocalDateTime startedAt;
    public LocalDateTime finishedAt;
    public Integer rowCount;
    public Long elapsedMillis;
    public String resultPath;
    public String errorCode;
    public String errorMessage;
}
