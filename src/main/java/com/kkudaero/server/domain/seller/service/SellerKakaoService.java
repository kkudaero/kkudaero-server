package com.kkudaero.server.domain.seller.service;

import com.kkudaero.server.domain.seller.dto.KakaoLoginRequest;
import com.kkudaero.server.domain.seller.dto.TokenResponse;
import com.kkudaero.server.domain.seller.entity.SellerWithdrawnEvent;
import com.kkudaero.server.domain.seller.error.SellerErrorCode;
import com.kkudaero.server.global.error.BusinessException;
import com.kkudaero.server.infra.kakao.KakaoAuthenticationException;
import com.kkudaero.server.infra.kakao.KakaoClient;
import com.kkudaero.server.infra.kakao.KakaoUnavailableException;
import com.kkudaero.server.infra.kakao.KakaoUser;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Service
@RequiredArgsConstructor
public class SellerKakaoService {

    private final KakaoClient kakaoClient;
    private final SellerService sellerService;

    public TokenResponse login(KakaoLoginRequest request) {
        KakaoUser kakaoUser = findKakaoUser(request);
        try {
            return sellerService.loginKakaoSeller(kakaoUser);
        } catch (DataIntegrityViolationException exception) {
            return sellerService.loginKakaoSeller(kakaoUser);
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void unlinkWithdrawnSeller(SellerWithdrawnEvent event) {
        try {
            kakaoClient.unlink(event.kakaoId());
        } catch (KakaoUnavailableException exception) {
            log.warn("탈퇴한 셀러의 카카오 연결을 끊지 못했습니다: {}", exception.getMessage());
        }
    }

    private KakaoUser findKakaoUser(KakaoLoginRequest request) {
        try {
            return kakaoClient.getUser(request.code(), request.redirectUri());
        } catch (KakaoAuthenticationException exception) {
            throw new BusinessException(SellerErrorCode.SELLER_KAKAO_LOGIN_FAILED);
        } catch (KakaoUnavailableException exception) {
            throw new BusinessException(SellerErrorCode.SELLER_KAKAO_LOGIN_UNAVAILABLE);
        }
    }
}
