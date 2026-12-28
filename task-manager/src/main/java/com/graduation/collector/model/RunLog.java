package com.graduation.collector.model;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

@TableName("run_log")
public class RunLog {
    @TableId(type = IdType.AUTO)
    public Long id;
    public Long runId;
    public LocalDateTime loggedAt;
    public String level;
    public String message;
}
