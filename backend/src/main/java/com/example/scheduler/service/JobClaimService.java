package com.example.scheduler.service;

import com.example.scheduler.domain.enums.JobStatus;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

@Service
public class JobClaimService {
    private final NamedParameterJdbcTemplate jdbcTemplate;

    public JobClaimService(NamedParameterJdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public Optional<UUID> claimNext(UUID workerId) {
        String sql = """
                WITH candidate AS (
                    SELECT j.id
                    FROM jobs j
                    JOIN job_queues q ON q.id = j.queue_id
                    WHERE j.status IN ('QUEUED', 'SCHEDULED')
                      AND q.status = 'ACTIVE'
                      AND j.available_at <= now()
                      AND (
                          SELECT count(1)
                          FROM jobs active
                          WHERE active.queue_id = j.queue_id
                            AND active.status IN ('CLAIMED', 'RUNNING')
                      ) < q.concurrency_limit
                    ORDER BY q.priority DESC, j.priority DESC, j.available_at ASC, j.created_at ASC
                    LIMIT 1
                    FOR UPDATE OF j SKIP LOCKED
                )
                UPDATE jobs j
                SET status = 'CLAIMED',
                    locked_by = :workerId,
                    locked_at = now(),
                    heartbeat_at = now(),
                    updated_at = now()
                FROM candidate
                WHERE j.id = candidate.id
                RETURNING j.id
                """;

        return jdbcTemplate.query(sql, new MapSqlParameterSource("workerId", workerId), rs -> {
            if (!rs.next()) {
                return Optional.empty();
            }
            return Optional.of(readUuid(rs));
        });
    }

    @Transactional
    public int recoverStaleJobs(OffsetDateTime heartbeatCutoff) {
        String sql = """
                UPDATE jobs
                SET status = 'QUEUED',
                    locked_by = NULL,
                    locked_at = NULL,
                    heartbeat_at = NULL,
                    last_error = 'Recovered after stale worker heartbeat',
                    updated_at = now()
                WHERE status IN ('CLAIMED', 'RUNNING')
                  AND heartbeat_at < :cutoff
                """;
        return jdbcTemplate.update(sql, new MapSqlParameterSource("cutoff", heartbeatCutoff));
    }

    @Transactional
    public int heartbeatJobs(UUID workerId) {
        String sql = """
                UPDATE jobs
                SET heartbeat_at = now(),
                    updated_at = now()
                WHERE locked_by = :workerId
                  AND status IN ('CLAIMED', 'RUNNING')
                """;
        return jdbcTemplate.update(sql, new MapSqlParameterSource("workerId", workerId));
    }

    private UUID readUuid(ResultSet rs) throws SQLException {
        return rs.getObject("id", UUID.class);
    }
}
