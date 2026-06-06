package dev.zaryxstudios.zaryxnear.grpc;

import com.google.protobuf.ByteString;
import io.grpc.stub.StreamObserver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import dev.zaryxstudios.zaryxnear.autogen.ApiDocGenerator;
import dev.zaryxstudios.zaryxnear.autogen.ScanMode;
import dev.zaryxstudios.zaryxnear.proto.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

/**
 * gRPC service that accepts JAR uploads, validates them, and generates
 * Markdown documentation using ASM bytecode analysis + Anthropic AI.
 *
 * Features:
 * - JAR magic-byte validation
 * - Configurable size limit (default 10 MB)
 * - In-memory cache keyed by SHA-256(content) + scan mode + package
 * - Automatic temp file cleanup
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GrpcAutogenService extends JarDocGeneratorGrpc.JarDocGeneratorImplBase {

    private static final byte[] JAR_MAGIC = {0x50, 0x4B, 0x03, 0x04}; // PK\x03\x04
    private static final int MAX_DISPLAY_SIZE = 1024; // truncate error messages

    private final ApiDocGenerator apiDocGenerator;

    @Value("${app.jar-upload.max-size-bytes:10485760}")
    private long maxJarSizeBytes;

    @Value("${app.cache.generated-docs.enabled:true}")
    private boolean cacheEnabled;

    @Value("${app.cache.generated-docs.max-size:100}")
    private int cacheMaxSize;

    /** Simple in-memory cache: SHA-256 hash → generated markdown */
    private final Map<String, CachedDoc> docsCache = new ConcurrentHashMap<>();

    @Override
    public void generateDocs(
            JarUploadRequest request,
            StreamObserver<JarDocsResponse> responseObserver
    ) {
        Path tempJar = null;
        Path tempOutput = null;

        try {
            // --- 1. Size validation ---
            byte[] jarContent = request.getJarContent().toByteArray();
            if (jarContent.length == 0) {
                sendError(responseObserver, "JAR content is empty");
                return;
            }
            if (jarContent.length > maxJarSizeBytes) {
                sendError(responseObserver,
                        "JAR exceeds maximum allowed size of " + maxJarSizeBytes / 1024 / 1024 + " MB " +
                        "(received: " + jarContent.length / 1024 / 1024 + " MB)");
                return;
            }

            // --- 2. Magic-byte validation (PK\x03\x04) ---
            if (!isValidJar(jarContent)) {
                sendError(responseObserver, "Invalid JAR file: missing ZIP/JAR magic bytes");
                return;
            }

            String fileName = sanitizeFileName(request.getFileName());
            ScanMode scanMode = request.getScanMode() == ScanModeProto.PACKAGE_SPECIFIC
                    ? ScanMode.PACKAGE_SPECIFIC
                    : ScanMode.FULL_JAR;
            String packagePath = request.hasPackagePath() ? request.getPackagePath() : null;

            // --- 3. Check cache ---
            if (cacheEnabled) {
                String cacheKey = buildCacheKey(jarContent, scanMode, packagePath);
                CachedDoc cached = docsCache.get(cacheKey);
                if (cached != null) {
                    log.info("Cache hit for JAR: {} (key={})", fileName, cacheKey);
                    JarDocsResponse response = JarDocsResponse.newBuilder()
                            .setSuccess(true)
                            .setMarkdownContent(cached.markdown)
                            .setClassesFound(cached.classesFound)
                            .build();
                    responseObserver.onNext(response);
                    responseObserver.onCompleted();
                    return;
                }
                log.info("Cache miss for JAR: {} (key={})", fileName, cacheKey);
            }

            // --- 4. Write temp file and generate ---
            tempJar = Files.createTempFile("zaryxnear-upload-", "-" + fileName);
            tempOutput = Files.createTempDirectory("zaryxnear-docs-output-");
            Files.write(tempJar, jarContent);

            apiDocGenerator.generateDocs(
                    tempJar.toString(),
                    tempOutput.toString(),
                    scanMode,
                    packagePath
            );

            String markdown = readGeneratedMarkdown(tempOutput);
            int classesFound = countClassesInMarkdown(markdown);

            // --- 5. Store in cache ---
            if (cacheEnabled) {
                String cacheKey = buildCacheKey(jarContent, scanMode, packagePath);
                if (docsCache.size() >= cacheMaxSize) {
                    // Evict one arbitrary entry
                    docsCache.values().stream().findFirst().ifPresent(first ->
                            docsCache.values().remove(first));
                }
                docsCache.put(cacheKey, new CachedDoc(markdown, classesFound));
                log.info("Cached docs for JAR: {} ({} classes)", fileName, classesFound);
            }

            JarDocsResponse response = JarDocsResponse.newBuilder()
                    .setSuccess(true)
                    .setMarkdownContent(markdown)
                    .setClassesFound(classesFound)
                    .build();

            responseObserver.onNext(response);
            responseObserver.onCompleted();

        } catch (Exception e) {
            log.error("Failed to generate docs for JAR: {}", request.getFileName(), e);
            String msg = e.getMessage();
            if (msg != null && msg.length() > MAX_DISPLAY_SIZE) {
                msg = msg.substring(0, MAX_DISPLAY_SIZE) + "... (truncated)";
            }
            sendError(responseObserver, msg != null ? msg : "Unknown error");

        } finally {
            cleanup(tempJar, tempOutput);
        }
    }

    // ---- Validation ----

    /** Checks whether the byte array starts with the ZIP/JAR magic number. */
    private boolean isValidJar(byte[] data) {
        if (data.length < 4) return false;
        return data[0] == JAR_MAGIC[0] && data[1] == JAR_MAGIC[1]
            && data[2] == JAR_MAGIC[2] && data[3] == JAR_MAGIC[3];
    }

    // ---- Cache ----

    /** Builds a deterministic cache key from content hash + scan parameters. */
    private String buildCacheKey(byte[] jarContent, ScanMode mode, String packagePath) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(jarContent);
            String hex = HexFormat.of().formatHex(hash);
            return hex + "|" + mode.name() + "|" + (packagePath != null ? packagePath : "");
        } catch (Exception e) {
            log.warn("SHA-256 not available, falling back to identity hash", e);
            return String.valueOf(Arrays.hashCode(jarContent)) + "|" + mode + "|" + packagePath;
        }
    }

    /** Simple in-memory cache entry. */
    private record CachedDoc(String markdown, int classesFound) {}

    // ---- Helpers ----

    private void sendError(StreamObserver<JarDocsResponse> observer, String message) {
        JarDocsResponse response = JarDocsResponse.newBuilder()
                .setSuccess(false)
                .setErrorMessage(message)
                .build();
        observer.onNext(response);
        observer.onCompleted();
    }

    private String sanitizeFileName(String fileName) {
        return fileName.replaceAll("[^a-zA-Z0-9.-]", "_");
    }

    private String readGeneratedMarkdown(Path outputDir) throws Exception {
        try (Stream<Path> files = Files.list(outputDir)) {
            return files
                .filter(p -> p.toString().endsWith(".md"))
                .findFirst()
                .map(p -> {
                    try {
                        return Files.readString(p);
                    } catch (Exception e) {
                        throw new RuntimeException(e);
                    }
                })
                .orElse("# No documentation generated\n");
        }
    }

    private int countClassesInMarkdown(String markdown) {
        return (int) markdown.lines()
                .filter(line -> line.startsWith("### Class:"))
                .count();
    }

    private void cleanup(Path tempJar, Path tempOutput) {
        try {
            if (tempJar != null) {
                Files.deleteIfExists(tempJar);
            }
            if (tempOutput != null) {
                try (Stream<Path> paths = Files.walk(tempOutput)) {
                    paths.sorted(Comparator.reverseOrder())
                        .forEach(p -> {
                            try {
                                Files.deleteIfExists(p);
                            } catch (Exception ignored) {}
                        });
                }
            }
        } catch (Exception e) {
            log.warn("Cleanup failed", e);
        }
    }
}
