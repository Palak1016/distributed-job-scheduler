package com.example.scheduler.service;

import com.example.scheduler.domain.RetryPolicy;
import com.example.scheduler.domain.enums.RetryStrategy;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;

@Component
public class RetryCalculator {
    public Duration calculateDelay(RetryPolicy policy, int failedAttemptNumber) {
        long base = Math.max(0, policy.getInitialDelaySeconds());
        long seconds = switch (policy.getStrategy()) {
            case FIXED -> base;
            case LINEAR -> base * Math.max(1, failedAttemptNumber);
            case EXPONENTIAL -> exponentialDelay(policy.getMultiplier(), base, failedAttemptNumber);
        };
        if (policy.getMaxDelaySeconds() > 0) {
            seconds = Math.min(seconds, policy.getMaxDelaySeconds());
        }
        return Duration.ofSeconds(seconds);
    }

    private long exponentialDelay(BigDecimal multiplier, long base, int failedAttemptNumber) {
        if (base == 0) {
            return 0;
        }
        double multiplierValue = multiplier == null
                ? 2.0
                : multiplier.setScale(4, RoundingMode.HALF_UP).doubleValue();
        return Math.round(base * Math.pow(multiplierValue, Math.max(0, failedAttemptNumber - 1)));
    }
}
