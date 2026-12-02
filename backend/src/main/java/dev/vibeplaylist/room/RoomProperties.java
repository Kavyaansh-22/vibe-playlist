package dev.vibeplaylist.room;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Bound from rooms.* in application.yml. */
@ConfigurationProperties(prefix = "rooms")
public record RoomProperties(Duration ttl, int maxMembers, int maxGenerations) {}
