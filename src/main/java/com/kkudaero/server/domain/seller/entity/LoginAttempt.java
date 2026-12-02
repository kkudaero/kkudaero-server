package com.kkudaero.server.domain.seller.entity;

import java.time.Duration;
import java.time.Instant;

import com.kkudaero.server.global.entity.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "login_attempts")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class LoginAttempt extends BaseTimeEntity {

    private static final int EMAIL_HASH_LENGTH = 64;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, updatable = false, unique = true, length = EMAIL_HASH_LENGTH)
    private String emailHash;

    @Column(nullable = false)
    private int failureCount;

    private Instant lastFailedAt;

    private Instant lockedUntil;

    private LoginAttempt(String emailHash) {
        this.emailHash = emailHash;
    }

    public static LoginAttempt create(String emailHash) {
        return new LoginAttempt(emailHash);
    }

    public boolean isLocked(Instant now) {
        return lockedUntil != null && lockedUntil.isAfter(now);
    }

    public void recordFailure(Instant now, int maxFailures, Duration lockDuration) {
        if (lastFailedAt != null && !lastFailedAt.plus(lockDuration).isAfter(now)) {
            failureCount = 0;
        }
        failureCount++;
        lastFailedAt = now;
        if (failureCount >= maxFailures) {
            lockedUntil = now.plus(lockDuration);
            failureCount = 0;
        }
    }
}
