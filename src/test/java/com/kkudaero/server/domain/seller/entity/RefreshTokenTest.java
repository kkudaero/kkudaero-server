package com.kkudaero.server.domain.seller.entity;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class RefreshTokenTest {

    private static final Duration GRACE = Duration.ofSeconds(10);
    private static final Instant USED_AT = Instant.parse("2026-12-03T03:00:00Z");

    @Test
    void 쓴_적_없는_토큰은_방금_쓴_토큰이_아니다() {
        RefreshToken token = RefreshToken.create(1L, "hash", USED_AT.plusSeconds(60));

        assertThat(token.isUsedWithin(GRACE, USED_AT)).isFalse();
    }

    @Test
    void 쓴_지_허용_시간이_지나지_않았으면_방금_쓴_토큰이다() {
        RefreshToken token = usedToken();

        assertThat(token.isUsedWithin(GRACE, USED_AT)).isTrue();
        assertThat(token.isUsedWithin(GRACE, USED_AT.plus(GRACE).minusMillis(1))).isTrue();
    }

    @Test
    void 쓴_지_허용_시간이_지났으면_방금_쓴_토큰이_아니다() {
        RefreshToken token = usedToken();

        assertThat(token.isUsedWithin(GRACE, USED_AT.plus(GRACE))).isFalse();
        assertThat(token.isUsedWithin(GRACE, USED_AT.plus(GRACE).plusSeconds(1))).isFalse();
    }

    @Test
    void 허용_시간이_0이면_방금_쓴_토큰으로_보지_않는다() {
        RefreshToken token = usedToken();

        assertThat(token.isUsedWithin(Duration.ZERO, USED_AT)).isFalse();
    }

    private RefreshToken usedToken() {
        RefreshToken token = RefreshToken.create(1L, "hash", USED_AT.plusSeconds(60));
        ReflectionTestUtils.setField(token, "usedAt", USED_AT);
        return token;
    }
}
