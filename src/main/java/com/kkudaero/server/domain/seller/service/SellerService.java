package com.kkudaero.server.domain.seller.service;

import java.util.Locale;
import java.util.Optional;

import com.kkudaero.server.domain.checklist.repository.ChecklistCompletionRepository;
import com.kkudaero.server.domain.notification.repository.NotificationRepository;
import com.kkudaero.server.domain.notification.repository.NotificationSettingRepository;
import com.kkudaero.server.domain.order.repository.OrderRepository;
import com.kkudaero.server.domain.seller.dto.LoginRequest;
import com.kkudaero.server.domain.seller.dto.PasswordChangeRequest;
import com.kkudaero.server.domain.seller.dto.SellerBusinessRequest;
import com.kkudaero.server.domain.seller.dto.SellerProfileRequest;
import com.kkudaero.server.domain.seller.dto.SellerResponse;
import com.kkudaero.server.domain.seller.dto.SignUpRequest;
import com.kkudaero.server.domain.seller.dto.TokenResponse;
import com.kkudaero.server.domain.seller.entity.LoginAttempt;
import com.kkudaero.server.domain.seller.entity.Seller;
import com.kkudaero.server.domain.seller.entity.SellerWithdrawnEvent;
import com.kkudaero.server.domain.seller.error.SellerErrorCode;
import com.kkudaero.server.domain.seller.repository.SellerRepository;
import com.kkudaero.server.global.error.BusinessException;
import com.kkudaero.server.global.error.GlobalErrorCode;
import com.kkudaero.server.infra.kakao.KakaoUser;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class SellerService {

    private final SellerRepository sellerRepository;
    private final OrderRepository orderRepository;
    private final NotificationRepository notificationRepository;
    private final NotificationSettingRepository notificationSettingRepository;
    private final ChecklistCompletionRepository checklistCompletionRepository;
    private final PasswordEncoder passwordEncoder;
    private final SellerTokenService sellerTokenService;
    private final LoginAttemptService loginAttemptService;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public SellerResponse createSeller(SignUpRequest request) {
        String email = normalizeEmail(request.email());
        if (sellerRepository.existsByEmail(email)) {
            throw new BusinessException(SellerErrorCode.SELLER_EMAIL_DUPLICATED);
        }

        Seller seller = Seller.create(email, passwordEncoder.encode(request.password()));
        try {
            return SellerResponse.from(sellerRepository.saveAndFlush(seller));
        } catch (DataIntegrityViolationException exception) {
            throw new BusinessException(SellerErrorCode.SELLER_EMAIL_DUPLICATED);
        }
    }

    @Transactional(noRollbackFor = BusinessException.class)
    public TokenResponse login(LoginRequest request) {
        String email = normalizeEmail(request.email());
        LoginAttempt attempt = loginAttemptService.createAttempt(email);
        Optional<Seller> seller = sellerRepository.findByEmail(email)
                .filter(Seller::hasPassword)
                .filter(found -> passwordEncoder.matches(request.password(), found.getPasswordHash()));
        if (seller.isEmpty()) {
            loginAttemptService.updateFailure(attempt);
            throw new BusinessException(SellerErrorCode.SELLER_LOGIN_FAILED);
        }

        loginAttemptService.deleteAttempt(email);
        return sellerTokenService.createTokens(seller.get().getId());
    }

    @Transactional
    public TokenResponse loginKakaoSeller(KakaoUser kakaoUser) {
        Seller seller = sellerRepository.findByKakaoId(kakaoUser.id())
                .orElseGet(() -> createKakaoSeller(kakaoUser));
        return sellerTokenService.createTokens(seller.getId());
    }

    @Transactional(readOnly = true)
    public SellerResponse getSeller(Long sellerId) {
        return SellerResponse.from(findSeller(sellerId));
    }

    @Transactional
    public SellerResponse updateProfile(Long sellerId, SellerProfileRequest request) {
        Seller seller = findSeller(sellerId);
        seller.changeName(request.name());
        return SellerResponse.from(seller);
    }

    @Transactional
    public SellerResponse updateBusiness(Long sellerId, SellerBusinessRequest request) {
        Seller seller = findSeller(sellerId);
        seller.changeBusiness(request.toBusiness());
        return SellerResponse.from(seller);
    }

    @Transactional
    public TokenResponse updatePassword(Long sellerId, PasswordChangeRequest request) {
        Seller seller = findSeller(sellerId);
        if (!seller.hasPassword()) {
            throw new BusinessException(SellerErrorCode.SELLER_PASSWORD_NOT_SET);
        }
        verifyPassword(seller, request.currentPassword());
        if (request.newPassword().equals(request.currentPassword())) {
            throw new BusinessException(SellerErrorCode.SELLER_PASSWORD_UNCHANGED);
        }

        seller.changePassword(passwordEncoder.encode(request.newPassword()));
        sellerTokenService.deleteTokens(sellerId);
        return sellerTokenService.createTokens(sellerId);
    }

    @Transactional
    public void deleteSeller(Long sellerId, String password) {
        Seller seller = findSeller(sellerId);
        if (seller.hasPassword()) {
            if (!StringUtils.hasText(password)) {
                throw new BusinessException(GlobalErrorCode.INVALID_REQUEST);
            }
            verifyPassword(seller, password);
        }

        if (seller.getEmail() != null) {
            loginAttemptService.deleteAttempt(seller.getEmail());
        }
        sellerTokenService.deleteTokens(sellerId);
        notificationRepository.deleteAllBySellerId(sellerId);
        notificationSettingRepository.deleteBySellerId(sellerId);
        checklistCompletionRepository.deleteAllBySellerId(sellerId);
        orderRepository.deleteAllBySellerId(sellerId);
        sellerRepository.deleteById(sellerId);
        if (seller.getKakaoId() != null) {
            eventPublisher.publishEvent(new SellerWithdrawnEvent(seller.getKakaoId()));
        }
    }

    private Seller createKakaoSeller(KakaoUser kakaoUser) {
        String email = kakaoUser.findVerifiedEmail()
                .map(this::normalizeEmail)
                .filter(found -> found.length() <= Seller.EMAIL_MAX_LENGTH)
                .orElse(null);
        if (email != null && sellerRepository.existsByEmail(email)) {
            throw new BusinessException(SellerErrorCode.SELLER_EMAIL_DUPLICATED);
        }
        return sellerRepository.saveAndFlush(Seller.createWithKakao(kakaoUser.id(), email));
    }

    private Seller findSeller(Long sellerId) {
        return sellerRepository.findById(sellerId)
                .orElseThrow(() -> new BusinessException(SellerErrorCode.SELLER_NOT_FOUND));
    }

    private void verifyPassword(Seller seller, String password) {
        if (!passwordEncoder.matches(password, seller.getPasswordHash())) {
            throw new BusinessException(SellerErrorCode.SELLER_PASSWORD_MISMATCH);
        }
    }

    private String normalizeEmail(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }
}
