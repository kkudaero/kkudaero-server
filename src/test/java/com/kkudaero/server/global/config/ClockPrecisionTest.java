package com.kkudaero.server.global.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import org.junit.jupiter.api.Test;

class ClockPrecisionTest {

    @Test
    void 시계는_DB가_저장하는_마이크로초까지만_돌려준다() {
        Clock clock = new ExchangeConfig().clock();

        Instant now = clock.instant();

        assertThat(now).isEqualTo(now.truncatedTo(ChronoUnit.MICROS));
        assertThat(clock.getZone()).isEqualTo(Clock.systemUTC().getZone());
    }
}
