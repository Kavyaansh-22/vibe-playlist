package dev.vibeplaylist.common;

import java.time.Clock;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(LimitProperties.class)
public class AppConfig {

    /** Injected wherever "now" matters, so tests can swap in a clock they control. */
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
