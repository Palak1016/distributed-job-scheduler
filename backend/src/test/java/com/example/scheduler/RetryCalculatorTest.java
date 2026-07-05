package com.example.scheduler;

import com.example.scheduler.domain.RetryPolicy;
import com.example.scheduler.domain.enums.RetryStrategy;
import com.example.scheduler.service.RetryCalculator;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class RetryCalculatorTest {
    private final RetryCalculator calculator = new RetryCalculator();

    @Test
    void fixedDelayKeepsTheSameDelay() {
        RetryPolicy policy = policy(RetryStrategy.FIXED, 10, 60, BigDecimal.valueOf(2));

        assertThat(calculator.calculateDelay(policy, 1)).hasSeconds(10);
        assertThat(calculator.calculateDelay(policy, 4)).hasSeconds(10);
    }

    @Test
    void linearDelayGrowsByAttemptNumber() {
        RetryPolicy policy = policy(RetryStrategy.LINEAR, 10, 60, BigDecimal.valueOf(2));

        assertThat(calculator.calculateDelay(policy, 1)).hasSeconds(10);
        assertThat(calculator.calculateDelay(policy, 3)).hasSeconds(30);
    }

    @Test
    void exponentialDelayUsesMultiplierAndCap() {
        RetryPolicy policy = policy(RetryStrategy.EXPONENTIAL, 5, 30, BigDecimal.valueOf(2));

        assertThat(calculator.calculateDelay(policy, 1)).hasSeconds(5);
        assertThat(calculator.calculateDelay(policy, 3)).hasSeconds(20);
        assertThat(calculator.calculateDelay(policy, 5)).hasSeconds(30);
    }

    private RetryPolicy policy(RetryStrategy strategy, int initialDelay, int maxDelay, BigDecimal multiplier) {
        RetryPolicy policy = new RetryPolicy();
        policy.setName("test");
        policy.setStrategy(strategy);
        policy.setMaxAttempts(5);
        policy.setInitialDelaySeconds(initialDelay);
        policy.setMaxDelaySeconds(maxDelay);
        policy.setMultiplier(multiplier);
        return policy;
    }
}
