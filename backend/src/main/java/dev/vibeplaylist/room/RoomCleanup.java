package dev.vibeplaylist.room;

import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Expired rooms are already invisible; this deletes them, because moods are personal. */
@Component
@EnableConfigurationProperties(RoomProperties.class)
public class RoomCleanup {

    private static final Logger log = LoggerFactory.getLogger(RoomCleanup.class);

    private final RoomStore rooms;

    public RoomCleanup(RoomStore rooms) {
        this.rooms = rooms;
    }

    @Scheduled(fixedRate = 1, initialDelay = 1, timeUnit = TimeUnit.HOURS)
    public void deleteExpired() {
        log.info("Deleted {} expired rooms", rooms.deleteExpired());
    }
}
