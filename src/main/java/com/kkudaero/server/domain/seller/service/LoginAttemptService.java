package com.kkudaero.server.domain.seller.service;

import java.time.Instant;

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

    private final LoginAttemptRepository loginAttemptRepository;
    private final LoginAttemptProperties properties;

    @Transactional(noRollbackFor = BusinessException.class)
    public LoginAttempt createAttempt(String email) {
        String emailHash = HashUtil.sha256Hex(email);
        LoginAttempt attempt = loginAttemptRepository.findByEmailHash(emailHash)
                .orElseGet(() -> loginAttemptRepository.saveAndFlush(LoginAttempt.create(emailHash)));
        if (attempt.isLocked(Instant.now())) {
            throw new BusinessException(SellerErrorCode.SELLER_LOGIN_LOCKED);
        }
        return attempt;
    }

    @Transactional
    public void updateFailure(LoginAttempt attempt) {
        attempt.recordFailure(Instant.now(), properties.maxFailures(), properties.lockDuration());
    }

    @Transactional
    public void deleteAttempt(String email) {
        loginAttemptRepository.deleteByEmailHash(HashUtil.sha256Hex(email));
    }

    @Transactional
    public int deleteStaleAttempts(Instant now) {
        return loginAttemptRepository.deleteStale(now.minus(properties.retention()), now);
    }
}
