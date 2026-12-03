package com.kkudaero.server.domain.seller.service;

import java.time.Clock;
import java.time.Instant;

import com.kkudaero.server.domain.seller.dto.TokenResponse;
import com.kkudaero.server.domain.seller.entity.RefreshToken;
import com.kkudaero.server.domain.seller.error.SellerErrorCode;
import com.kkudaero.server.domain.seller.repository.RefreshTokenRepository;
import com.kkudaero.server.global.error.BusinessException;
import com.kkudaero.server.global.security.AccessTokenIssuer;
import com.kkudaero.server.global.security.JwtProperties;
import com.kkudaero.server.global.security.RefreshTokenGenerator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SellerTokenService {

    private final RefreshTokenRepository refreshTokenRepository;
    private final AccessTokenIssuer accessTokenIssuer;
    private final RefreshTokenGenerator refreshTokenGenerator;
    private final JwtProperties jwtProperties;
    private final Clock clock;

    @Transactional
    public TokenResponse createTokens(Long sellerId) {
        Instant now = clock.instant();
        refreshTokenRepository.deleteExpiredBySellerId(sellerId, now);
        return issue(sellerId, now);
    }

    @Transactional(noRollbackFor = BusinessException.class)
    public TokenResponse updateTokens(String refreshTokenValue) {
        Instant now = clock.instant();
        RefreshToken refreshToken = refreshTokenRepository
                .findByTokenHash(refreshTokenGenerator.hash(refreshTokenValue))
                .orElseThrow(() -> new BusinessException(SellerErrorCode.SELLER_REFRESH_TOKEN_INVALID));
        Long sellerId = refreshToken.getSellerId();

        if (refreshToken.isExpired(now)) {
            refreshTokenRepository.deleteExpiredBySellerId(sellerId, now);
            throw new BusinessException(SellerErrorCode.SELLER_REFRESH_TOKEN_INVALID);
        }
        if (refreshTokenRepository.markUsed(refreshToken.getId(), now) == 0 && !isUsedJustBefore(refreshToken, now)) {
            refreshTokenRepository.deleteAllBySellerId(sellerId);
            throw new BusinessException(SellerErrorCode.SELLER_REFRESH_TOKEN_INVALID);
        }
        return issue(sellerId, now);
    }

    @Transactional
    public void deleteToken(String refreshTokenValue) {
        refreshTokenRepository.deleteByTokenHash(refreshTokenGenerator.hash(refreshTokenValue));
    }

    @Transactional
    public void deleteTokens(Long sellerId) {
        refreshTokenRepository.deleteAllBySellerId(sellerId);
    }

    @Transactional
    public int deleteExpiredTokens(Instant now) {
        return refreshTokenRepository.deleteExpired(now);
    }

    private boolean isUsedJustBefore(RefreshToken staleToken, Instant now) {
        return refreshTokenRepository.findById(staleToken.getId())
                .filter(used -> used.isUsedWithin(jwtProperties.refreshTokenReuseGrace(), now))
                .isPresent();
    }

    private TokenResponse issue(Long sellerId, Instant now) {
        String value = refreshTokenGenerator.generate();
        Instant expiresAt = now.plus(jwtProperties.refreshTokenTtl());
        refreshTokenRepository.save(RefreshToken.create(sellerId, refreshTokenGenerator.hash(value), expiresAt));
        return TokenResponse.of(accessTokenIssuer.issue(sellerId), value, expiresAt);
    }
}
