package dev.zaryxstudios.zaryxnear.ai;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Orchestrates the generation of Minecraft plugins using NVIDIA AI.
 *
 * <p>Takes a high-level plugin description, builds specialized prompts,
 * calls the AI, and returns the generated source code.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PluginGeneratorService {

    private final NvidiaAiClient aiClient;
    private final PluginPromptBuilder promptBuilder;

    /**
     * Generates a complete Minecraft plugin from a natural-language description.
     *
     * @param description      what the plugin should do
     * @param minecraftVersion target Minecraft version
     * @param serverPlatform   server software (Bukkit, Spigot, Paper)
     * @param features         list of features
     * @param packageName      base Java package
     * @param pluginName       plugin name
     * @param additionalInfo   extra context
     * @return the complete generated source code and configuration files
     */
    public String generatePlugin(
            String description,
            String minecraftVersion,
            String serverPlatform,
            List<String> features,
            String packageName,
            String pluginName,
            String additionalInfo
    ) {
        log.info("Generating plugin: name={}, version={}, platform={}",
                pluginName, minecraftVersion, serverPlatform);

        String systemPrompt = promptBuilder.getSystemPrompt();
        String userPrompt = promptBuilder.buildUserPrompt(
                description, minecraftVersion, serverPlatform,
                features, packageName, pluginName, additionalInfo
        );

        log.debug("User prompt length: {} chars", userPrompt.length());

        String result = aiClient.chat(systemPrompt, userPrompt);

        log.info("Plugin generated successfully ({} chars)", result.length());
        return result;
    }

    /**
     * Convenience overload for minimal input.
     */
    public String generatePlugin(String description) {
        return generatePlugin(
                description,
                "1.21.1",
                "Paper",
                List.of(),
                "com.example.plugin",
                "CustomPlugin",
                null
        );
    }
}
