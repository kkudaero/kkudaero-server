package com.kkudaero.server.domain.seller.service;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

import com.kkudaero.server.domain.seller.entity.LoginAttempt;
import com.kkudaero.server.domain.seller.error.SellerErrorCode;
import com.kkudaero.server.domain.seller.repository.LoginAttemptRepository;
import com.kkudaero.server.global.error.BusinessException;
import com.kkudaero.server.global.util.HashUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class LoginAttemptService {

    private static final int MAX_CREATE_TRIES = 3;

    private final LoginAttemptRepository loginAttemptRepository;
    private final LoginAttemptProperties properties;
    private final Clock clock;

    @Transactional(noRollbackFor = BusinessException.class)
    public LoginAttempt createAttempt(String email) {
        String emailHash = HashUtil.sha256Hex(email);
        Instant now = clock.instant();
        LoginAttempt attempt = getLockedAttempt(emailHash, now);
        if (attempt.isLocked(now)) {
            throw new BusinessException(SellerErrorCode.SELLER_LOGIN_LOCKED);
        }
        return attempt;
    }

    @Transactional
    public void updateFailure(LoginAttempt attempt) {
        attempt.recordFailure(clock.instant(), properties.maxFailures(), properties.lockDuration());
    }

    @Transactional
    public void deleteAttempt(String email) {
        loginAttemptRepository.deleteByEmailHash(HashUtil.sha256Hex(email));
    }

    @Transactional
    public int deleteStaleAttempts(Instant now) {
        return loginAttemptRepository.deleteStale(now.minus(properties.retention()), now);
    }

    private LoginAttempt getLockedAttempt(String emailHash, Instant now) {
        for (int tries = 0; tries < MAX_CREATE_TRIES; tries++) {
            loginAttemptRepository.insertIfAbsent(emailHash, now);
            Optional<LoginAttempt> attempt = loginAttemptRepository.findByEmailHash(emailHash);
            if (attempt.isPresent()) {
                return attempt.get();
            }
        }
        throw new IllegalStateException("login attempt row kept disappearing");
    }
}
