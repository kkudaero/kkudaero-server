package com.kkudaero.server.domain.seller.service;

import java.time.Clock;
import java.time.Instant;
import java.util.function.ToIntFunction;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class SellerCleanupScheduler {

    private final SellerTokenService sellerTokenService;
    private final LoginAttemptService loginAttemptService;
    private final Clock clock;

    @Scheduled(
            fixedDelayString = "${kkudaero.cleanup.interval}",
            initialDelayString = "${kkudaero.cleanup.initial-delay}"
    )
    public void deleteExpiredRecords() {
        Instant now = clock.instant();
        delete("만료된 리프레시 토큰", sellerTokenService::deleteExpiredTokens, now);
        delete("오래된 로그인 실패 기록", loginAttemptService::deleteStaleAttempts, now);
    }

    private void delete(String target, ToIntFunction<Instant> deletion, Instant now) {
        try {
            log.info("{} {}건을 지웠습니다.", target, deletion.applyAsInt(now));
        } catch (RuntimeException exception) {
            log.warn("{} 정리가 실패했습니다: {}", target, exception.getClass().getSimpleName());
        }
    }
}
