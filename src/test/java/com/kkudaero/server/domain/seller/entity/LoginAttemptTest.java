package com.kkudaero.server.domain.seller.entity;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.Test;

class LoginAttemptTest {

    private static final int MAX_FAILURES = 3;
    private static final Duration LOCK_DURATION = Duration.ofMinutes(15);
    private static final Instant NOW = Instant.parse("2026-12-02T03:00:00Z");

    @Test
    void 기준보다_적게_실패하면_잠기지_않는다() {
        LoginAttempt attempt = LoginAttempt.create("hash");

        fail(attempt, NOW, MAX_FAILURES - 1);

        assertThat(attempt.isLocked(NOW)).isFalse();
        assertThat(attempt.getFailureCount()).isEqualTo(MAX_FAILURES - 1);
    }

    @Test
    void 기준만큼_실패하면_정한_시간_동안_잠기고_그_뒤에_풀린다() {
        LoginAttempt attempt = LoginAttempt.create("hash");

        fail(attempt, NOW, MAX_FAILURES);

        assertThat(attempt.isLocked(NOW)).isTrue();
        assertThat(attempt.isLocked(NOW.plus(LOCK_DURATION).minusSeconds(1))).isTrue();
        assertThat(attempt.isLocked(NOW.plus(LOCK_DURATION))).isFalse();
    }

    @Test
    void 잠금이_풀린_뒤에는_실패_횟수를_처음부터_다시_센다() {
        LoginAttempt attempt = LoginAttempt.create("hash");
        fail(attempt, NOW, MAX_FAILURES);
        Instant afterLock = NOW.plus(LOCK_DURATION);

        fail(attempt, afterLock, MAX_FAILURES - 1);

        assertThat(attempt.isLocked(afterLock)).isFalse();
    }

    @Test
    void 오래된_실패는_세지_않는다() {
        LoginAttempt attempt = LoginAttempt.create("hash");
        fail(attempt, NOW, MAX_FAILURES - 1);
        Instant later = NOW.plus(LOCK_DURATION);

        fail(attempt, later, 1);

        assertThat(attempt.isLocked(later)).isFalse();
        assertThat(attempt.getFailureCount()).isEqualTo(1);
    }

    private static void fail(LoginAttempt attempt, Instant now, int times) {
        for (int count = 0; count < times; count++) {
            attempt.recordFailure(now, MAX_FAILURES, LOCK_DURATION);
        }
    }
}
