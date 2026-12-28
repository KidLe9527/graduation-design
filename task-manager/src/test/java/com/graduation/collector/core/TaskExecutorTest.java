package com.graduation.collector.core;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TaskExecutorTest {
    @TempDir
    Path temp;
    private final ObjectMapper mapper = new ObjectMapper();
    private TaskExecutor executor;
    private HttpServer server;
    private String baseUrl;

    @BeforeEach
    void prepare() throws IOException {
        executor = new TaskExecutor(List.of(new CsvDataSourceAdapter(), new HttpJsonDataSourceAdapter(mapper)),
                new JsonLinesResultWriter(temp.resolve("results"), mapper));
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/orders", exchange -> respond(exchange, 200,
                "[{\"order_id\":1001},{\"order_id\":1002},{\"order_id\":1003}]"));
        server.createContext("/invalid", exchange -> respond(exchange, 200, "[{\"order_id\":1001,}]"));
        server.createContext("/wrong-shape", exchange -> respond(exchange, 200, "[1,2,3]"));
        server.createContext("/unavailable", exchange -> respond(exchange, 503, "Unavailable"));
        server.start();
        baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    @Test
    void validCsvWritesThreeRecordsAndRetainsQuoting() throws Exception {
        Path csv = temp.resolve("orders.csv");
        Files.writeString(csv, "order_id,customer,amount\r\n"
                + "1001,\"North, Ltd.\",38.50\r\n"
                + "1002,\"Retail \"\"East\"\"\",75.00\r\n"
                + "1003,\"South\nMarket\",12.00", UTF_8);
        CollectionResult result = executor.execute(1, SourceType.CSV, csv.toString());
        assertThat(result.rowCount()).isEqualTo(3);
        List<String> lines = Files.readAllLines(result.resultPath(), UTF_8);
        assertThat(lines).hasSize(3);
        assertThat(mapper.readTree(lines.get(0)).get("customer").asText()).isEqualTo("North, Ltd.");
        assertThat(mapper.readTree(lines.get(1)).get("customer").asText()).isEqualTo("Retail \"East\"");
        assertThat(mapper.readTree(lines.get(2)).get("customer").asText()).isEqualTo("South\nMarket");
    }

    @Test
    void malformedCsvReportsBadFormatAndDoesNotWriteResult() throws IOException {
        Path csv = temp.resolve("bad.csv");
        Files.writeString(csv, "order_id,customer,amount\n1001,North Market\n", UTF_8);
        assertFailure(2, SourceType.CSV, csv.toString(), FailureCode.BAD_FORMAT);
    }

    @Test
    void missingCsvReportsMissingSource() {
        assertFailure(3, SourceType.CSV, temp.resolve("missing.csv").toString(), FailureCode.MISSING_SOURCE);
    }

    @Test
    void validHttpJsonUsesTheSameExecutorAndWritesThreeRecords() throws Exception {
        CollectionResult result = executor.execute(4, SourceType.HTTP, baseUrl + "/orders");
        assertThat(result.rowCount()).isEqualTo(3);
        List<String> lines = Files.readAllLines(result.resultPath(), UTF_8);
        assertThat(lines).hasSize(3);
        assertThat(mapper.readTree(lines.get(0)).get("order_id").asInt()).isEqualTo(1001);
    }

    @Test
    void inaccessibleHttpReportsRequestFailure() throws IOException {
        int port;
        try (ServerSocket socket = new ServerSocket(0, 1, java.net.InetAddress.getLoopbackAddress())) {
            port = socket.getLocalPort();
        }
        assertFailure(5, SourceType.HTTP, "http://127.0.0.1:" + port + "/orders", FailureCode.HTTP_REQUEST_FAILED);
    }

    @Test
    void nonSuccessHttpStatusReportsRequestFailure() {
        assertFailure(6, SourceType.HTTP, baseUrl + "/unavailable", FailureCode.HTTP_REQUEST_FAILED);
    }

    @Test
    void invalidHttpJsonReportsBadJson() {
        assertFailure(7, SourceType.HTTP, baseUrl + "/invalid", FailureCode.BAD_JSON);
    }

    @Test
    void jsonArrayOfNonObjectsReportsBadJson() {
        assertFailure(8, SourceType.HTTP, baseUrl + "/wrong-shape", FailureCode.BAD_JSON);
    }

    private void assertFailure(long id, SourceType type, String location, FailureCode expected) {
        CollectionFailure failure = assertThrows(CollectionFailure.class, () -> executor.execute(id, type, location));
        assertThat(failure.code()).isEqualTo(expected);
        assertThat(temp.resolve("results").resolve(Long.toString(id)).resolve("result.jsonl")).doesNotExist();
    }

    private static void respond(com.sun.net.httpserver.HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        try (var output = exchange.getResponseBody()) {
            output.write(bytes);
        }
    }
}
