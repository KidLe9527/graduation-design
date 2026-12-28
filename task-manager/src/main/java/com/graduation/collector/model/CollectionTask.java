package com.graduation.collector.model;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

@TableName("collection_task")
public class CollectionTask {
    @TableId(type = IdType.AUTO)
    public Long id;
    public Long dataSourceId;
    public String name;
    public LocalDateTime createdAt;
}
