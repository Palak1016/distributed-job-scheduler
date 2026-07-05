package com.example.scheduler.worker;

import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class DefaultJobExecutor implements JobExecutor {
    private final RestClient restClient;

    public DefaultJobExecutor(RestClient.Builder builder) {
        this.restClient = builder.build();
    }

    @Override
    public Map<String, Object> execute(JobRun jobRun) throws Exception {
        Map<String, Object> payload = jobRun.payload() == null ? Map.of() : jobRun.payload();
        if (Boolean.TRUE.equals(payload.get("fail"))) {
            throw new IllegalStateException(String.valueOf(payload.getOrDefault("message", "Requested failure")));
        }
        Object sleepMs = payload.get("sleepMs");
        if (sleepMs instanceof Number number && number.longValue() > 0) {
            Thread.sleep(Math.min(number.longValue(), 30_000L));
        }
        String kind = String.valueOf(payload.getOrDefault("kind", "echo"));
        if ("http".equalsIgnoreCase(kind)) {
            return executeHttp(payload);
        }
        return new LinkedHashMap<>(Map.of(
                "jobId", jobRun.jobId().toString(),
                "attempt", jobRun.attemptNumber(),
                "echo", payload
        ));
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> executeHttp(Map<String, Object> payload) {
        String url = String.valueOf(payload.get("url"));
        if (url == null || url.isBlank() || "null".equals(url)) {
            throw new IllegalArgumentException("HTTP job requires payload.url");
        }
        HttpMethod method = HttpMethod.valueOf(String.valueOf(payload.getOrDefault("method", "GET")).toUpperCase());
        Object body = payload.get("body");
        RestClient.RequestBodySpec spec = restClient.method(method).uri(url);
        ResponseEntity<String> response = body == null
                ? spec.retrieve().toEntity(String.class)
                : spec.body(body).retrieve().toEntity(String.class);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("status", response.getStatusCode().value());
        result.put("body", response.getBody());
        result.put("headers", response.getHeaders().toSingleValueMap());
        return result;
    }
}
