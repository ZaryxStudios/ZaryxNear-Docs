package dev.zaryxstudios.zaryxnear.grpc;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.grpc.MethodDescriptor;
import io.grpc.ServerServiceDefinition;
import io.grpc.ServiceDescriptor;
import io.grpc.stub.ServerCalls;
import io.grpc.stub.StreamObserver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import dev.zaryxstudios.zaryxnear.ai.PluginGeneratorService;
import dev.zaryxstudios.zaryxnear.dto.PluginRequest;
import dev.zaryxstudios.zaryxnear.dto.PluginResponse;
import org.springframework.stereotype.Service;

import javax.annotation.PostConstruct;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;

/**
 * gRPC service for generating Minecraft plugins using NVIDIA AI.
 *
 * <p>Uses JSON marshalling (Jackson) for request/response serialization,
 * avoiding the need for protobuf code generation. The proto file
 * {@code plugin_generator.proto} is kept as a reference contract.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GrpcPluginService implements io.grpc.BindableService {

    private static final String SERVICE_NAME = "zaryxnear.plugin.PluginGenerator";

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final MethodDescriptor<PluginRequest, PluginResponse> METHOD_GENERATE_PLUGIN =
            MethodDescriptor.<PluginRequest, PluginResponse>newBuilder()
                    .setType(MethodDescriptor.MethodType.UNARY)
                    .setFullMethodName(MethodDescriptor.generateFullMethodName(SERVICE_NAME, "GeneratePlugin"))
                    .setRequestMarshaller(jsonMarshaller(PluginRequest.class))
                    .setResponseMarshaller(jsonMarshaller(PluginResponse.class))
                    .build();

    private final PluginGeneratorService pluginGeneratorService;

    @PostConstruct
    void init() {
        log.info("gRPC PluginGenerator service registered: {}", SERVICE_NAME);
    }

    public void generatePlugin(
            PluginRequest request,
            StreamObserver<PluginResponse> responseObserver
    ) {
        try {
            log.info("Plugin generation request: name={}, version={}, platform={}, features={}",
                    request.pluginName(),
                    request.minecraftVersion(),
                    request.serverPlatform(),
                    request.features());

            String sourceCode = pluginGeneratorService.generatePlugin(
                    request.description(),
                    request.minecraftVersion(),
                    request.serverPlatform(),
                    request.features(),
                    request.packageName(),
                    request.pluginName(),
                    request.additionalInfo()
            );

            PluginResponse response = PluginResponse.success(sourceCode);
            responseObserver.onNext(response);
            responseObserver.onCompleted();

        } catch (Exception e) {
            log.error("Plugin generation failed", e);
            responseObserver.onNext(PluginResponse.error("Generation failed: " + e.getMessage()));
            responseObserver.onCompleted();
        }
    }

    @Override
    public ServerServiceDefinition bindService() {
        return ServerServiceDefinition.builder(
                        new ServiceDescriptor(SERVICE_NAME, METHOD_GENERATE_PLUGIN))
                .addMethod(METHOD_GENERATE_PLUGIN,
                        ServerCalls.asyncUnaryCall(
                                (request, responseObserver) ->
                                        generatePlugin(request, responseObserver)
                        ))
                .build();
    }

    // ---- JSON marshaller for gRPC ----

    private static <T> MethodDescriptor.Marshaller<T> jsonMarshaller(Class<T> clazz) {
        return new MethodDescriptor.Marshaller<>() {
            @Override
            public InputStream stream(T value) {
                try {
                    ByteArrayOutputStream baos = new ByteArrayOutputStream();
                    MAPPER.writeValue(baos, value);
                    return new ByteArrayInputStream(baos.toByteArray());
                } catch (Exception e) {
                    throw new RuntimeException("Failed to serialize " + clazz.getSimpleName(), e);
                }
            }

            @Override
            public T parse(InputStream stream) {
                try {
                    return MAPPER.readValue(stream, clazz);
                } catch (Exception e) {
                    throw new RuntimeException("Failed to deserialize " + clazz.getSimpleName(), e);
                }
            }
        };
    }
}
