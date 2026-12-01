package dev.vibeplaylist.llm;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Bound from the gemini.* keys in application.yml. */
@ConfigurationProperties(prefix = "gemini")
public record GeminiProperties(String apiKey, String model) {}
