package com.pydlove.workcove.system.interfaces.rest;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.lang.management.ManagementFactory;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CompletableFuture;

@RestController
@RequestMapping("/api/system")
public class SystemController {

    private final DataSource dataSource;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final String version;
    private final String releaseCode;
    private final Instant processStartedAt;

    public SystemController(
            DataSource dataSource,
            ObjectMapper objectMapper,
            @Value("${workcove.version:0.2.8}") String version,
            @Value("${workcove.release-code:}") String releaseCode) {
        this.dataSource = dataSource;
        this.objectMapper = objectMapper;
        this.version = version;
        this.releaseCode = releaseCode;
        this.processStartedAt = Instant.ofEpochMilli(
                ManagementFactory.getRuntimeMXBean().getStartTime());
        this.httpClient = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofMillis(700))
                .build();
    }

    @GetMapping("/health")
    public HealthResponse health() {
        DatabaseHealth database = databaseHealth();
        return new HealthResponse(
                "UP",
                database.up() ? "UP" : "DOWN",
                Instant.now(),
                version,
                releaseCode,
                processStartedAt,
                database.version(),
                database.startedAt()
        );
    }

    @GetMapping("/services")
    public ServicesResponse services() {
        CompletableFuture<ServiceStatusResponse> clientBackend = probeService(
                "client-backend",
                "客户端后端",
                "backend",
                "127.0.0.1:8890",
                "http://127.0.0.1:8890/api/system/health");
        CompletableFuture<ServiceStatusResponse> devFrontend = probeService(
                "dev-frontend",
                "开发前端",
                "frontend",
                "127.0.0.1:32581",
                "http://127.0.0.1:32581/version.json");
        CompletableFuture<ServiceStatusResponse> devBackend = probeService(
                "dev-backend",
                "开发后端",
                "backend",
                "127.0.0.1:8790",
                "http://127.0.0.1:8790/api/system/health");
        DatabaseHealth database = databaseHealth();
        ServiceStatusResponse databaseService = new ServiceStatusResponse(
                "mysql",
                "MySQL",
                "database",
                "127.0.0.1:3306",
                database.up() ? "UP" : "DOWN",
                database.version(),
                "",
                database.startedAt());

        return new ServicesResponse(
                Instant.now(),
                List.of(
                        clientBackend.join(),
                        devFrontend.join(),
                        devBackend.join(),
                        databaseService));
    }

    private CompletableFuture<ServiceStatusResponse> probeService(
            String id,
            String name,
            String kind,
            String endpoint,
            String url) {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofMillis(1200))
                .header("Accept", "application/json")
                .GET()
                .build();
        return httpClient.sendAsync(
                        request,
                        HttpResponse.BodyHandlers.ofString())
                .thenApply((response) -> {
                    if (response.statusCode() != 200) {
                        return unavailable(
                                id,
                                name,
                                kind,
                                endpoint);
                    }
                    try {
                        JsonNode body = objectMapper.readTree(
                                response.body());
                        String status = body.path("status").asText("UP");
                        return new ServiceStatusResponse(
                                id,
                                name,
                                kind,
                                endpoint,
                                "UP".equalsIgnoreCase(status)
                                        ? "UP"
                                        : "DOWN",
                                body.path("version").asText(""),
                                body.path("releaseCode").asText(""),
                                instant(body.path("startedAt").asText("")));
                    } catch (Exception ignored) {
                        return unavailable(
                                id,
                                name,
                                kind,
                                endpoint);
                    }
                })
                .exceptionally((ignored) -> unavailable(
                        id,
                        name,
                        kind,
                        endpoint));
    }

    private static ServiceStatusResponse unavailable(
            String id,
            String name,
            String kind,
            String endpoint) {
        return new ServiceStatusResponse(
                id,
                name,
                kind,
                endpoint,
                "DOWN",
                "",
                "",
                null);
    }

    private DatabaseHealth databaseHealth() {
        try (Connection connection = dataSource.getConnection()) {
            if (!connection.isValid(2)) {
                return new DatabaseHealth(false, "", null);
            }
            String databaseVersion = connection.getMetaData()
                    .getDatabaseProductVersion();
            Instant startedAt = null;
            try (Statement statement = connection.createStatement();
                 ResultSet result = statement.executeQuery(
                         "SHOW GLOBAL STATUS LIKE 'Uptime'")) {
                if (result.next()) {
                    long uptime = result.getLong(2);
                    if (uptime >= 0) {
                        startedAt = Instant.now().minusSeconds(uptime);
                    }
                }
            } catch (Exception ignored) {
                // Uptime is optional; status and version remain available.
            }
            return new DatabaseHealth(true, databaseVersion, startedAt);
        } catch (Exception ignored) {
            return new DatabaseHealth(false, "", null);
        }
    }

    private static Instant instant(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return Instant.parse(value);
        } catch (Exception ignored) {
            return null;
        }
    }

    public record HealthResponse(
            String status,
            String database,
            Instant checkedAt,
            String version,
            String releaseCode,
            Instant startedAt,
            String databaseVersion,
            Instant databaseStartedAt
    ) {
    }

    public record ServicesResponse(
            Instant checkedAt,
            List<ServiceStatusResponse> services
    ) {
    }

    public record ServiceStatusResponse(
            String id,
            String name,
            String kind,
            String endpoint,
            String status,
            String version,
            String releaseCode,
            Instant startedAt
    ) {
    }

    private record DatabaseHealth(
            boolean up,
            String version,
            Instant startedAt
    ) {
    }
}
