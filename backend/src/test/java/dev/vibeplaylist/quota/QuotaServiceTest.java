package dev.vibeplaylist.quota;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

import dev.vibeplaylist.TestcontainersConfiguration;
import dev.vibeplaylist.common.LimitProperties;
import dev.vibeplaylist.ratelimit.MutableClock;

/** Runs against a real (throwaway) Postgres, because the atomic SQL is the thing under test. */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class QuotaServiceTest {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");

    @Autowired
    private JdbcClient jdbc;

    // 2026-12-02 22:00 IST (16:30 UTC): 2 hours before the Indian day ends.
    private final MutableClock clock = new MutableClock(Instant.parse("2026-12-02T16:30:00Z"));

    private QuotaService quota() {
        return new QuotaService(jdbc, clock, new LimitProperties(5, 3, 60, 240, IST));
    }

    private static String newGuest() {
        return UUID.randomUUID().toString();
    }

    @Test
    void newGuestHasFullQuotaResettingAtIndianMidnight() {
        QuotaStatus status = quota().status(newGuest());

        assertThat(status.limit()).isEqualTo(5);
        assertThat(status.used()).isZero();
        assertThat(status.remaining()).isEqualTo(5);
        assertThat(status.resetsAt()).isEqualTo(Instant.parse("2026-12-02T18:30:00Z")); // 00:00 IST on Dec 3
    }

    @Test
    void fiveReservationsAllowedThenSixthRejected() {
        QuotaService quota = quota();
        String guest = newGuest();

        for (int i = 0; i < 5; i++) {
            quota.reserve(guest);
        }

        QuotaExceededException e = catchThrowableOfType(QuotaExceededException.class, () -> quota.reserve(guest));
        assertThat(e.getResetsAt()).isEqualTo(Instant.parse("2026-12-02T18:30:00Z"));
        assertThat(quota.status(guest).remaining()).isZero();
    }

    @Test
    void releasingAReservationGivesTheSlotBack() {
        QuotaService quota = quota();
        String guest = newGuest();
        quota.reserve(guest);
        Reservation second = quota.reserve(guest);

        quota.release(second);

        assertThat(quota.status(guest).used()).isEqualTo(1);
    }

    @Test
    void guestsHaveSeparateQuotas() {
        QuotaService quota = quota();
        String a = newGuest();
        for (int i = 0; i < 5; i++) quota.reserve(a);

        assertThat(quota.status(newGuest()).remaining()).isEqualTo(5);
    }

    @Test
    void quotaResetsWhenTheIndianDayChanges() {
        QuotaService quota = quota();
        String guest = newGuest();
        for (int i = 0; i < 5; i++) quota.reserve(guest);

        clock.advance(Duration.ofHours(2)); // 00:00 IST, Dec 3 (still Dec 2 in UTC!)

        assertThat(quota.status(guest).remaining()).isEqualTo(5);
        quota.reserve(guest); // does not throw
    }

    @Test
    void releaseAfterMidnightRefundsTheDayItWasTakenFrom() {
        QuotaService quota = quota();
        String guest = newGuest();
        Reservation lateNight = quota.reserve(guest);    // Dec 2
        clock.advance(Duration.ofHours(3));             // now Dec 3 IST
        quota.reserve(guest);                           // Dec 3: used = 1

        quota.release(lateNight);

        assertThat(quota.status(guest).used()).as("Dec 3 untouched").isEqualTo(1);
    }

    @Test
    void concurrentRequestsCannotExceedTheQuota() throws Exception {
        QuotaService quota = quota();
        String guest = newGuest();
        AtomicInteger succeeded = new AtomicInteger();
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(20);

        for (int i = 0; i < 20; i++) {
            pool.submit(() -> {
                start.await();
                try {
                    quota.reserve(guest);
                    succeeded.incrementAndGet();
                } catch (QuotaExceededException expected) {
                    // over the limit
                }
                return null;
            });
        }
        start.countDown();
        pool.shutdown();
        assertThat(pool.awaitTermination(20, TimeUnit.SECONDS)).isTrue();

        assertThat(succeeded.get()).isEqualTo(5);
        assertThat(quota.status(guest).used()).isEqualTo(5);
    }
}
