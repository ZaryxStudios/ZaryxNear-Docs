package dev.zaryxstudios.zaryxnear.ai;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Recover;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.Map;

/**
 * HTTP client for NVIDIA AI Foundation Models API (OpenAI-compatible).
 *
 * <p>Uses the {@code /v1/chat/completions} endpoint with the configured model.
 * Supports automatic retry with exponential backoff via Spring Retry.
 *
 * @see <a href="https://build.nvidia.com/docs">NVIDIA API Docs</a>
 */
@Slf4j
@Service
public class NvidiaAiClient {

    private final RestTemplate restTemplate;
    private final String endpoint;
    private final String apiKey;
    private final String model;
    private final int maxTokens;
    private final double temperature;

    public NvidiaAiClient(
            RestTemplate restTemplate,
            @Value("${nvidia.endpoint}") String endpoint,
            @Value("${nvidia.api-key}") String apiKey,
            @Value("${nvidia.model}") String model,
            @Value("${nvidia.max-tokens}") int maxTokens,
            @Value("${nvidia.temperature}") double temperature
    ) {
        this.restTemplate = restTemplate;
        this.endpoint = endpoint;
        this.apiKey = apiKey;
        this.model = model;
        this.maxTokens = maxTokens;
        this.temperature = temperature;

        if (apiKey == null || apiKey.isBlank() || "YOUR_NVIDIA_API_KEY".equals(apiKey)) {
            log.warn("NVIDIA_API_KEY is not set. Set it in application.yml or as an environment variable.");
        }
    }

    /**
     * Sends a chat completion request to the NVIDIA API and returns the response text.
     *
     * @param systemPrompt the system-level instruction
     * @param userPrompt   the user request
     * @return the generated text response
     */
    @Retryable(
            retryFor = RestClientException.class,
            maxAttemptsExpression = "${nvidia.retry.max-attempts:3}",
            backoff = @Backoff(
                    delayExpression = "${nvidia.retry.initial-backoff-ms:1000}",
                    multiplier = 2.0,
                    maxDelayExpression = "${nvidia.retry.max-backoff-ms:10000}"
            )
    )
    public String chat(String systemPrompt, String userPrompt) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException("NVIDIA_API_KEY is not configured");
        }

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBearerAuth(apiKey);

        var requestBody = Map.of(
                "model", model,
                "messages", List.of(
                        Map.of("role", "system", "content", systemPrompt),
                        Map.of("role", "user", "content", userPrompt)
                ),
                "temperature", temperature,
                "max_tokens", maxTokens,
                "top_p", 0.95
        );

        HttpEntity<Map<String, Object>> request = new HttpEntity<>(requestBody, headers);

        log.debug("Sending request to NVIDIA AI: model={}, maxTokens={}", model, maxTokens);

        ResponseEntity<NvidiaResponse> response = restTemplate.postForEntity(
                endpoint, request, NvidiaResponse.class
        );

        if (response.getBody() == null
                || response.getBody().choices() == null
                || response.getBody().choices().isEmpty()) {
            throw new RestClientException("Empty response from NVIDIA API");
        }

        String content = response.getBody().choices().get(0).message().content();
        log.info("NVIDIA AI response received ({} tokens used)",
                response.getBody().usage() != null ? response.getBody().usage().totalTokens() : "?");

        return content;
    }

    /**
     * Fallback when all retries are exhausted.
     */
    @Recover
    public String recover(RestClientException e, String systemPrompt, String userPrompt) {
        log.error("All NVIDIA API retries exhausted for prompt (system={}chars, user={}chars)",
                systemPrompt.length(), userPrompt.length(), e);
        throw new RuntimeException("Failed to generate AI response after retries: " + e.getMessage(), e);
    }

    // ---- DTOs ----

    public record NvidiaResponse(
            String id,
            String object,
            long created,
            String model,
            List<Choice> choices,
            Usage usage
    ) {}

    public record Choice(
            int index,
            Message message,
            @JsonProperty("finish_reason") String finishReason
    ) {}

    public record Message(
            String role,
            String content
    ) {}

    public record Usage(
            @JsonProperty("prompt_tokens") int promptTokens,
            @JsonProperty("completion_tokens") int completionTokens,
            @JsonProperty("total_tokens") int totalTokens
    ) {}
}
