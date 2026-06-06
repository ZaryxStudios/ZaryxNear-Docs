package dev.zaryxstudios.zaryxnear.dto;

/**
 * Response DTO for AI-powered plugin generation.
 *
 * @param success      whether generation succeeded
 * @param sourceCode   the complete generated plugin source
 * @param errorMessage error description if failed
 * @param tokensUsed   approximate tokens consumed
 */
public record PluginResponse(
        boolean success,
        String sourceCode,
        String errorMessage,
        long tokensUsed
) {
    public static PluginResponse success(String sourceCode) {
        return new PluginResponse(true, sourceCode, null, 0);
    }

    public static PluginResponse error(String message) {
        return new PluginResponse(false, null, message, 0);
    }
}
