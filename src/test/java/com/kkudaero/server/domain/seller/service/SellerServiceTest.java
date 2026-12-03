package com.kkudaero.server.domain.seller.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.time.Instant;
import java.util.Optional;

import com.kkudaero.server.domain.seller.dto.LoginRequest;
import com.kkudaero.server.domain.seller.dto.PasswordChangeRequest;
import com.kkudaero.server.domain.seller.dto.SellerResponse;
import com.kkudaero.server.domain.seller.dto.SignUpRequest;
import com.kkudaero.server.domain.seller.dto.TokenResponse;
import com.kkudaero.server.domain.seller.entity.LoginAttempt;
import com.kkudaero.server.domain.seller.entity.Seller;
import com.kkudaero.server.domain.seller.error.SellerErrorCode;
import com.kkudaero.server.domain.seller.repository.SellerRepository;
import com.kkudaero.server.global.error.BusinessException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class SellerServiceTest {

    private static final String EMAIL = "seller@example.com";
    private static final String PASSWORD = "password-1234";
    private static final String PASSWORD_HASH = "hashed-password";
    private static final String NEW_PASSWORD = "new-password-5678";
    private static final String NEW_PASSWORD_HASH = "hashed-new-password";
    private static final LoginAttempt ATTEMPT = LoginAttempt.create("email-hash");

    @Mock
    private SellerRepository sellerRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private SellerTokenService sellerTokenService;

    @Mock
    private LoginAttemptService loginAttemptService;

    @InjectMocks
    private SellerService sellerService;

    @Test
    void 가입하면_이메일을_소문자로_정리하고_비밀번호는_해시로_저장한다() {
        given(sellerRepository.existsByEmail(EMAIL)).willReturn(false);
        given(passwordEncoder.encode(PASSWORD)).willReturn(PASSWORD_HASH);
        given(sellerRepository.saveAndFlush(any(Seller.class))).willAnswer(invocation -> invocation.getArgument(0));

        SellerResponse response = sellerService.createSeller(new SignUpRequest("  Seller@Example.com ", PASSWORD));

        ArgumentCaptor<Seller> captor = ArgumentCaptor.forClass(Seller.class);
        verify(sellerRepository).saveAndFlush(captor.capture());
        assertThat(captor.getValue().getEmail()).isEqualTo(EMAIL);
        assertThat(captor.getValue().getPasswordHash()).isEqualTo(PASSWORD_HASH);
        assertThat(response.email()).isEqualTo(EMAIL);
    }

    @Test
    void 이미_가입한_이메일이면_가입에_실패한다() {
        given(sellerRepository.existsByEmail(EMAIL)).willReturn(true);

        assertThatThrownBy(() -> sellerService.createSeller(new SignUpRequest(EMAIL, PASSWORD)))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(SellerErrorCode.SELLER_EMAIL_DUPLICATED);
        verify(sellerRepository, never()).saveAndFlush(any(Seller.class));
    }

    @Test
    void 비밀번호가_맞으면_발급한_토큰을_돌려준다() {
        Instant expiresAt = Instant.parse("2026-11-27T01:00:00Z");
        TokenResponse tokens = new TokenResponse("access", expiresAt, "refresh", expiresAt);
        given(sellerRepository.findByEmail(EMAIL)).willReturn(Optional.of(Seller.create(EMAIL, PASSWORD_HASH)));
        given(passwordEncoder.matches(PASSWORD, PASSWORD_HASH)).willReturn(true);
        given(sellerTokenService.createTokens(any())).willReturn(tokens);

        TokenResponse response = sellerService.login(new LoginRequest(EMAIL, PASSWORD));

        assertThat(response).isEqualTo(tokens);
        verify(loginAttemptService).deleteAttempt(EMAIL);
        verify(loginAttemptService, never()).updateFailure(any());
    }

    @Test
    void 비밀번호가_틀리면_실패를_기록하고_로그인에_실패한다() {
        given(loginAttemptService.createAttempt(EMAIL)).willReturn(ATTEMPT);
        given(sellerRepository.findByEmail(EMAIL)).willReturn(Optional.of(Seller.create(EMAIL, PASSWORD_HASH)));
        given(passwordEncoder.matches(PASSWORD, PASSWORD_HASH)).willReturn(false);

        assertThatThrownBy(() -> sellerService.login(new LoginRequest(EMAIL, PASSWORD)))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(SellerErrorCode.SELLER_LOGIN_FAILED);
        verify(loginAttemptService).updateFailure(ATTEMPT);
        verify(sellerTokenService, never()).createTokens(any());
    }

    @Test
    void 가입하지_않은_이메일도_실패를_기록하고_비밀번호가_틀렸을_때와_같은_오류로_실패한다() {
        given(loginAttemptService.createAttempt(EMAIL)).willReturn(ATTEMPT);
        given(sellerRepository.findByEmail(EMAIL)).willReturn(Optional.empty());

        assertThatThrownBy(() -> sellerService.login(new LoginRequest(EMAIL, PASSWORD)))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(SellerErrorCode.SELLER_LOGIN_FAILED);
        verify(loginAttemptService).updateFailure(ATTEMPT);
    }

    @Test
    void 잠긴_이메일이면_비밀번호를_확인하지_않고_실패한다() {
        given(loginAttemptService.createAttempt(EMAIL))
                .willThrow(new BusinessException(SellerErrorCode.SELLER_LOGIN_LOCKED));

        assertThatThrownBy(() -> sellerService.login(new LoginRequest(EMAIL, PASSWORD)))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(SellerErrorCode.SELLER_LOGIN_LOCKED);
        verify(passwordEncoder, never()).matches(any(), any());
    }

    @Test
    void 없는_셀러를_조회하면_실패한다() {
        given(sellerRepository.findById(1L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> sellerService.getSeller(1L))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(SellerErrorCode.SELLER_NOT_FOUND);
    }

    @Test
    void 비밀번호를_바꾸면_새_해시를_저장하고_이전_토큰을_지운_뒤_새_토큰을_돌려준다() {
        Instant expiresAt = Instant.parse("2026-11-27T01:00:00Z");
        TokenResponse tokens = new TokenResponse("access", expiresAt, "refresh", expiresAt);
        Seller seller = Seller.create(EMAIL, PASSWORD_HASH);
        given(sellerRepository.findById(1L)).willReturn(Optional.of(seller));
        given(passwordEncoder.matches(PASSWORD, PASSWORD_HASH)).willReturn(true);
        given(passwordEncoder.encode(NEW_PASSWORD)).willReturn(NEW_PASSWORD_HASH);
        given(sellerTokenService.createTokens(1L)).willReturn(tokens);

        TokenResponse response = sellerService.updatePassword(1L, new PasswordChangeRequest(PASSWORD, NEW_PASSWORD));

        assertThat(response).isEqualTo(tokens);
        assertThat(seller.getPasswordHash()).isEqualTo(NEW_PASSWORD_HASH);
        InOrder inOrder = inOrder(sellerTokenService);
        inOrder.verify(sellerTokenService).deleteTokens(1L);
        inOrder.verify(sellerTokenService).createTokens(1L);
    }

    @Test
    void 현재_비밀번호가_틀리면_비밀번호와_토큰을_바꾸지_않는다() {
        Seller seller = Seller.create(EMAIL, PASSWORD_HASH);
        given(sellerRepository.findById(1L)).willReturn(Optional.of(seller));
        given(passwordEncoder.matches(PASSWORD, PASSWORD_HASH)).willReturn(false);

        assertThatThrownBy(() -> sellerService.updatePassword(1L, new PasswordChangeRequest(PASSWORD, NEW_PASSWORD)))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(SellerErrorCode.SELLER_PASSWORD_MISMATCH);
        assertThat(seller.getPasswordHash()).isEqualTo(PASSWORD_HASH);
        verify(sellerTokenService, never()).deleteTokens(any());
    }

    @Test
    void 새_비밀번호가_현재와_같으면_비밀번호와_토큰을_바꾸지_않는다() {
        Seller seller = Seller.create(EMAIL, PASSWORD_HASH);
        given(sellerRepository.findById(1L)).willReturn(Optional.of(seller));
        given(passwordEncoder.matches(PASSWORD, PASSWORD_HASH)).willReturn(true);

        assertThatThrownBy(() -> sellerService.updatePassword(1L, new PasswordChangeRequest(PASSWORD, PASSWORD)))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(SellerErrorCode.SELLER_PASSWORD_UNCHANGED);
        verify(passwordEncoder, never()).encode(any());
        verify(sellerTokenService, never()).deleteTokens(any());
    }

    @Test
    void 중복_확인을_지난_뒤_저장에서_유일_제약에_걸려도_이메일_중복으로_실패한다() {
        given(sellerRepository.existsByEmail(EMAIL)).willReturn(false);
        given(passwordEncoder.encode(PASSWORD)).willReturn(PASSWORD_HASH);
        given(sellerRepository.saveAndFlush(any(Seller.class)))
                .willThrow(new DataIntegrityViolationException("uk_sellers_email"));

        assertThatThrownBy(() -> sellerService.createSeller(new SignUpRequest(EMAIL, PASSWORD)))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(SellerErrorCode.SELLER_EMAIL_DUPLICATED);
    }
}
