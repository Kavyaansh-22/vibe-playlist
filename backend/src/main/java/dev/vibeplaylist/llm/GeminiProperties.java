package dev.vibeplaylist.llm;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Bound from the gemini.* keys in application.yml. */
@ConfigurationProperties(prefix = "gemini")
public record GeminiProperties(String apiKey, String model) {

    /** A record prints every field by default, which could put the key in a log. */
    @Override
    public String toString() {
        return "GeminiProperties[model=" + model + "]";
    }
}
