package dev.vibeplaylist.common;

import java.time.ZoneId;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Bound from limits.* in application.yml.
 *
 * @param dailyPlaylists     AI playlists per guest per day
 * @param generatePerMinute  playlist generations per IP per minute
 * @param requestsPerMinute  all API requests per IP per minute
 * @param roomPollsPerMinute room views per IP per minute; friends on one Wi-Fi share an IP, so it is high
 * @param zone               time zone whose midnight resets the daily quota
 */
@ConfigurationProperties(prefix = "limits")
public record LimitProperties(int dailyPlaylists, int generatePerMinute, int requestsPerMinute, int roomPollsPerMinute,
                              ZoneId zone) {}
