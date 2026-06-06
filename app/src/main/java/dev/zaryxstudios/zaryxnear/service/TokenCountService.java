package dev.zaryxstudios.zaryxnear.service;

import org.springframework.stereotype.Service;

/**
 * Token counter that estimates token count using a GPT-family-compatible heuristic.
 * - 1 token ≈ 4 characters for most Latin text
 * - Adjusts for code/markdown density
 * - For production with Anthropic/Claude, replace with a proper tokenizer
 *   (e.g., Anthropic's tokenizer or tiktoken)
 */
@Service
public class TokenCountService {

    /**
     * Estimates token count using character-based heuristics.
     * More accurate than simple whitespace splitting for markdown/code content.
     */
    public long countTokens(String text) {
        if (text == null || text.isBlank()) {
            return 0;
        }

        // Characters per token ratio: ~4 for English text, ~3.5 for code-heavy content
        double charCount = text.length();
        double codeRatio = estimateCodeDensity(text);

        // Adjust ratio based on code density (code has more tokens per char)
        double ratio = 4.0 - (codeRatio * 1.0); // 4.0 for pure text, 3.0 for pure code

        return Math.max(1, (long) Math.ceil(charCount / ratio));
    }

    /**
     * Estimates the proportion of the content that looks like code.
     */
    private double estimateCodeDensity(String text) {
        long totalLines = text.lines().count();
        if (totalLines == 0) return 0.0;

        long codeLines = text.lines()
                .filter(line -> line.startsWith("    ") ||
                        line.startsWith("\t") ||
                        line.startsWith("```") ||
                        line.startsWith("public ") ||
                        line.startsWith("private ") ||
                        line.startsWith("class ") ||
                        line.startsWith("interface ") ||
                        line.startsWith("import ") ||
                        line.startsWith("package ") ||
                        line.startsWith("@") ||
                        line.contains("();") ||
                        line.contains(" {\n") ||
                        line.contains(" = ") && (line.contains(";") || line.contains(",")))
                .count();

        return (double) codeLines / totalLines;
    }
}
