package com.example.scheduler;

import com.example.scheduler.domain.enums.JobType;
import com.example.scheduler.worker.DefaultJobExecutor;
import com.example.scheduler.worker.JobRun;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DefaultJobExecutorTest {
    private final DefaultJobExecutor executor = new DefaultJobExecutor(RestClient.builder());

    @Test
    void echoJobReturnsAttemptAndPayload() throws Exception {
        UUID jobId = UUID.randomUUID();
        JobRun run = new JobRun(jobId, UUID.randomUUID(), JobType.IMMEDIATE, Map.of("kind", "echo", "value", 42), 2);

        Map<String, Object> result = executor.execute(run);

        assertThat(result).containsEntry("jobId", jobId.toString());
        assertThat(result).containsEntry("attempt", 2);
        assertThat(result.get("echo")).isInstanceOf(Map.class);
    }

    @Test
    void failurePayloadThrows() {
        JobRun run = new JobRun(UUID.randomUUID(), UUID.randomUUID(), JobType.IMMEDIATE, Map.of("fail", true, "message", "boom"), 1);

        assertThatThrownBy(() -> executor.execute(run))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("boom");
    }
}
