package dev.vibeplaylist.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

import dev.vibeplaylist.llm.GeminiProperties;

class WebConfigTest {

    private final WebConfig config = new WebConfig(new LimitProperties(5, 3, 60, 240, ZoneOffset.UTC), Clock.systemUTC());

    @Test
    void refusesPlainCookiesOnAnHttpsSite() {
        assertThatThrownBy(() -> config.guestIdFilter(false, "https://vibe.example"))
                .hasMessageContaining("SECURE_COOKIES");
    }

    @Test
    void acceptsSecureCookiesOnHttpsAndPlainOnesLocally() {
        assertThat(config.guestIdFilter(true, "https://vibe.example")).isNotNull();
        assertThat(config.guestIdFilter(false, "http://127.0.0.1:8080")).isNotNull();
    }

    @Test
    void printingTheGeminiSettingsHidesTheKey() {
        assertThat(new GeminiProperties("secret-key", "m").toString()).doesNotContain("secret-key");
    }
}
