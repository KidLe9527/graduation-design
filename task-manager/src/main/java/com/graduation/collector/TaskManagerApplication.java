package com.graduation.collector;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.graduation.collector.core.CsvDataSourceAdapter;
import com.graduation.collector.core.HttpJsonDataSourceAdapter;
import com.graduation.collector.core.JsonLinesResultWriter;
import com.graduation.collector.core.TaskExecutor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

import java.nio.file.Path;
import java.util.List;

@SpringBootApplication
public class TaskManagerApplication {
    public static void main(String[] args) {
        SpringApplication.run(TaskManagerApplication.class, args);
    }

    @Bean
    TaskExecutor taskExecutor(ObjectMapper mapper, @Value("${collector.result-directory}") String resultDirectory) {
        return new TaskExecutor(
                List.of(new CsvDataSourceAdapter(), new HttpJsonDataSourceAdapter(mapper)),
                new JsonLinesResultWriter(Path.of(resultDirectory), mapper));
    }
}
