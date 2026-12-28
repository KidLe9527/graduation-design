package com.graduation.collector.core;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static java.nio.charset.StandardCharsets.UTF_8;

public class HttpJsonDataSourceAdapter implements DataSourceAdapter {
    private final HttpClient client;
    private final ObjectMapper mapper;

    public HttpJsonDataSourceAdapter(ObjectMapper mapper) {
        this.mapper = mapper;
        this.client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
    }

    @Override
    public SourceType type() {
        return SourceType.HTTP;
    }

    @Override
    public List<Map<String, Object>> read(String location) throws CollectionFailure {
        HttpResponse<String> response = request(location);
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new CollectionFailure(FailureCode.HTTP_REQUEST_FAILED,
                    "HTTP request returned status " + response.statusCode() + ".");
        }
        return parse(response.body());
    }

    private HttpResponse<String> request(String location) throws CollectionFailure {
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(location))
                    .header("Accept", "application/json")
                    .timeout(Duration.ofSeconds(5))
                    .GET()
                    .build();
            return client.send(request, HttpResponse.BodyHandlers.ofString(UTF_8));
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new CollectionFailure(FailureCode.HTTP_REQUEST_FAILED, "HTTP request interrupted.", exception);
        } catch (IOException | IllegalArgumentException exception) {
            String detail = exception.getMessage();
            throw new CollectionFailure(FailureCode.HTTP_REQUEST_FAILED,
                    "HTTP request failed: " + exception.getClass().getSimpleName()
                            + (detail == null ? "" : " - " + detail), exception);
        }
    }

    private List<Map<String, Object>> parse(String body) throws CollectionFailure {
        JsonNode root;
        try {
            root = mapper.reader().with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).readTree(body);
        } catch (JsonProcessingException exception) {
            throw new CollectionFailure(FailureCode.BAD_JSON, "Invalid JSON response: " + exception.getOriginalMessage(), exception);
        }
        if (root == null || !root.isArray()) {
            throw new CollectionFailure(FailureCode.BAD_JSON, "Expected a JSON array of objects.");
        }

        List<Map<String, Object>> records = new ArrayList<>();
        for (JsonNode item : root) {
            if (!item.isObject()) {
                throw new CollectionFailure(FailureCode.BAD_JSON, "JSON item " + (records.size() + 1) + " must be an object.");
            }
            records.add(mapper.convertValue(item, new TypeReference<LinkedHashMap<String, Object>>() {}));
        }
        return records;
    }
}
