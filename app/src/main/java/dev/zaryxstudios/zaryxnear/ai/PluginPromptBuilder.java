package dev.zaryxstudios.zaryxnear.ai;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Builds specialized prompts for Minecraft plugin generation.
 *
 * <p>Constructs system-level instructions and user prompts tailored to
 * Bukkit/Spigot/Paper API, covering versions 1.8 through 1.21.1.
 */
@Slf4j
@Component
public class PluginPromptBuilder {

    private static final String SYSTEM_PROMPT = """
            You are an expert Minecraft plugin developer with deep knowledge of:
            - Bukkit / Spigot / Paper API (versions 1.8 through 1.21.1)
            - Java 8 through Java 21
            - Maven and Gradle build systems
            - Plugin.yml configuration
            - NMS (net.minecraft.server) and CraftBukkit internals
            - ACF, CommandAPI, and other command frameworks
            - ProtocolLib, PlaceholderAPI, Vault, and other major APIs
            - Modern Paper API (Entity API, Component API, Adventure)

            ## CRITICAL RULES
            1. Generate COMPLETE, production-ready Java code — never use placeholders like `// ... existing code`.
            2. Always include complete `plugin.yml` content.
            3. Use proper error handling and edge case coverage.
            4. Follow Java naming conventions and best practices.
            5. Use {@code final} for parameters and local variables where appropriate.
            6. Include proper null checks and input validation.
            7. Add JavaDoc comments for public methods.
            8. Ensure thread-safety when accessing shared state.
            9. Use Paper-idiomatic APIs when targeting Paper 1.16.5+.
            10. Never use deprecated methods without a comment explaining the alternative.
            11. Include the complete Maven `pom.xml` or Gradle `build.gradle` dependency section.
            12. The output must be structured with clear sections: Files, Dependencies, Usage.
            """;

    /**
     * Builds the user prompt from a plugin request.
     *
     * @param description      what the plugin should do
     * @param minecraftVersion target Minecraft version (e.g., "1.21.1")
     * @param serverPlatform   server software (Bukkit, Spigot, Paper, etc.)
     * @param features         list of features to include
     * @param packageName      base Java package (e.g., "com.example.myplugin")
     * @param pluginName       name of the plugin
     * @param additionalInfo   any extra context or constraints
     * @return the formatted user prompt
     */
    public String buildUserPrompt(
            String description,
            String minecraftVersion,
            String serverPlatform,
            List<String> features,
            String packageName,
            String pluginName,
            String additionalInfo
    ) {
        StringBuilder prompt = new StringBuilder();

        prompt.append("Generate a complete Minecraft plugin with the following specifications:\n\n");
        prompt.append("## Plugin Information\n");
        prompt.append("- **Name:** ").append(pluginName != null ? pluginName : "CustomPlugin").append("\n");
        prompt.append("- **Description:** ").append(description != null ? description : "A Minecraft plugin").append("\n");
        prompt.append("- **Target Version:** ").append(minecraftVersion != null ? minecraftVersion : "1.21.1").append("\n");
        prompt.append("- **Server Platform:** ").append(serverPlatform != null ? serverPlatform : "Paper").append("\n");
        prompt.append("- **Package:** ").append(packageName != null ? packageName : "com.example.plugin").append("\n");

        if (features != null && !features.isEmpty()) {
            prompt.append("\n## Required Features\n");
            for (int i = 0; i < features.size(); i++) {
                prompt.append(i + 1).append(". ").append(features.get(i)).append("\n");
            }
        }

        if (additionalInfo != null && !additionalInfo.isBlank()) {
            prompt.append("\n## Additional Information\n");
            prompt.append(additionalInfo).append("\n");
        }

        prompt.append("""
                
                ## Required Output Structure
                For each file, show the filename as a level-3 heading (###) followed by the complete code.
                
                ### Files to include:
                1. `plugin.yml` — complete plugin manifest
                2. `pom.xml` — Maven build file with all dependencies (or build.gradle)
                3. `Main.java` — main plugin class extending JavaPlugin
                4. Additional classes as needed for the features
                
                ### Important:
                - All code must be complete and compilable
                - Use proper event registration (getServer().getPluginManager().registerEvents())
                - Register commands in plugin.yml and implement CommandExecutor or TabCompleter
                - Save default config and use config.yml for configurable values
                """);

        return prompt.toString();
    }

    public String getSystemPrompt() {
        return SYSTEM_PROMPT;
    }
}
