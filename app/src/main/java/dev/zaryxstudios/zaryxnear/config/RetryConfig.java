package dev.zaryxstudios.zaryxnear.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.retry.backoff.ExponentialBackOffPolicy;
import org.springframework.retry.policy.SimpleRetryPolicy;
import org.springframework.retry.support.RetryTemplate;

/**
 * Configures a reusable RetryTemplate with exponential backoff for
 * resilient calls to external APIs (e.g., NVIDIA AI).
 *
 * <p>Settings are driven by {@code nvidia.retry.*} properties:
 * <ul>
 *   <li>{@code max-attempts} — total retry attempts (default 3)</li>
 *   <li>{@code initial-backoff-ms} — initial backoff interval (default 1000ms)</li>
 *   <li>{@code max-backoff-ms} — maximum backoff interval (default 10000ms)</li>
 * </ul>
 */
@Slf4j
@Configuration
public class RetryConfig {

    @Value("${nvidia.retry.max-attempts:3}")
    private int maxAttempts;

    @Value("${nvidia.retry.initial-backoff-ms:1000}")
    private long initialBackoff;

    @Value("${nvidia.retry.max-backoff-ms:10000}")
    private long maxBackoff;

    @Bean
    public RetryTemplate retryTemplate() {
        SimpleRetryPolicy retryPolicy = new SimpleRetryPolicy();
        retryPolicy.setMaxAttempts(maxAttempts);

        ExponentialBackOffPolicy backOffPolicy = new ExponentialBackOffPolicy();
        backOffPolicy.setInitialInterval(initialBackoff);
        backOffPolicy.setMaxInterval(maxBackoff);
        backOffPolicy.setMultiplier(2.0);

        RetryTemplate template = new RetryTemplate();
        template.setRetryPolicy(retryPolicy);
        template.setBackOffPolicy(backOffPolicy);

        log.info("Configured RetryTemplate: maxAttempts={}, initialBackoff={}ms, maxBackoff={}ms",
                maxAttempts, initialBackoff, maxBackoff);

        return template;
    }
}
