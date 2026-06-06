package dev.zaryxstudios.zaryxnear.dto;

import java.util.List;

/**
 * Request DTO for AI-powered plugin generation.
 *
 * @param description      what the plugin should do (required)
 * @param minecraftVersion target Minecraft version (default "1.21.1")
 * @param serverPlatform   server software (default "Paper")
 * @param features         specific feature list
 * @param packageName      base Java package
 * @param pluginName       plugin display name
 * @param additionalInfo   extra constraints or context
 */
public record PluginRequest(
        String description,
        String minecraftVersion,
        String serverPlatform,
        List<String> features,
        String packageName,
        String pluginName,
        String additionalInfo
) {
    public PluginRequest {
        if (description == null || description.isBlank()) {
            throw new IllegalArgumentException("description is required");
        }
        if (minecraftVersion == null) minecraftVersion = "1.21.1";
        if (serverPlatform == null) serverPlatform = "Paper";
        if (features == null) features = List.of();
        if (packageName == null) packageName = "com.example.plugin";
        if (pluginName == null) pluginName = "CustomPlugin";
    }
}
