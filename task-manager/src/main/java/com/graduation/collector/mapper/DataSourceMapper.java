package com.graduation.collector.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.graduation.collector.model.DataSourceRecord;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface DataSourceMapper extends BaseMapper<DataSourceRecord> {}
