package dev.zaryxstudios.zaryxnear.config;

import io.grpc.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

import java.util.Objects;

/**
 * gRPC server interceptor that validates API keys on incoming requests.
 *
 * <p>Clients must provide a valid API key via the {@code X-API-Key} metadata header.
 * The expected key is configured via {@code app.grpc.api-key} property.
 * Set it to empty or {@code none} to disable authentication (e.g., for local dev).
 *
 * <p>For production, also enable TLS (see {@code spring.grpc.server.*} properties).
 */
@Slf4j
@Configuration
public class GrpcAuthInterceptor implements ServerInterceptor {

    private static final Metadata.Key<String> API_KEY_HEADER =
            Metadata.Key.of("X-API-Key", Metadata.ASCII_STRING_MARSHALLER);

    private final String expectedApiKey;

    public GrpcAuthInterceptor(
            @Value("${app.grpc.api-key:}") String expectedApiKey
    ) {
        this.expectedApiKey = expectedApiKey;
        if (expectedApiKey == null || expectedApiKey.isBlank() || "none".equalsIgnoreCase(expectedApiKey)) {
            log.warn("gRPC authentication is DISABLED — set 'app.grpc.api-key' to enable");
        } else {
            log.info("gRPC authentication is ENABLED");
        }
    }

    @Override
    public <ReqT, RespT> ServerCall.Listener<ReqT> interceptCall(
            ServerCall<ReqT, RespT> call,
            Metadata headers,
            ServerCallHandler<ReqT, RespT> next
    ) {
        // Skip auth check if no key is configured
        if (expectedApiKey == null || expectedApiKey.isBlank() || "none".equalsIgnoreCase(expectedApiKey)) {
            return next.startCall(call, headers);
        }

        String providedKey = headers.get(API_KEY_HEADER);

        if (!Objects.equals(expectedApiKey, providedKey)) {
            log.warn("gRPC request rejected: invalid or missing API key (method={})",
                    call.getMethodDescriptor().getFullMethodName());

            call.close(
                    Status.UNAUTHENTICATED.withDescription("Invalid or missing API key. " +
                            "Provide it via the 'X-API-Key' metadata header."),
                    new Metadata()
            );
            return new ServerCall.Listener<>() {
                // no-op listener for rejected calls
            };
        }

        return next.startCall(call, headers);
    }
}
