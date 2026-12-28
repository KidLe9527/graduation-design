package com.graduation.collector.model;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

@TableName("data_source")
public class DataSourceRecord {
    @TableId(type = IdType.AUTO)
    public Long id;
    public String name;
    public String type;
    public String location;
    public LocalDateTime createdAt;
}
