package com.kkudaero.server.domain.seller.error;

import com.kkudaero.server.global.error.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum SellerErrorCode implements ErrorCode {

    SELLER_EMAIL_DUPLICATED(HttpStatus.CONFLICT, "이미 가입한 이메일입니다."),
    SELLER_LOGIN_FAILED(HttpStatus.UNAUTHORIZED, "이메일 또는 비밀번호가 올바르지 않습니다."),
    SELLER_LOGIN_LOCKED(HttpStatus.TOO_MANY_REQUESTS, "로그인에 여러 번 실패했습니다. 잠시 뒤 다시 시도해 주세요."),
    SELLER_REFRESH_TOKEN_INVALID(HttpStatus.UNAUTHORIZED, "로그인이 만료됐습니다. 다시 로그인해 주세요."),
    SELLER_PASSWORD_MISMATCH(HttpStatus.FORBIDDEN, "비밀번호가 올바르지 않습니다."),
    SELLER_PASSWORD_NOT_SET(HttpStatus.BAD_REQUEST, "카카오로 가입한 계정은 비밀번호가 없습니다."),
    SELLER_KAKAO_LOGIN_FAILED(HttpStatus.UNAUTHORIZED, "카카오 로그인에 실패했습니다. 다시 시도해 주세요."),
    SELLER_KAKAO_LOGIN_UNAVAILABLE(
            HttpStatus.SERVICE_UNAVAILABLE, "카카오 로그인을 처리하지 못했습니다. 잠시 뒤 다시 시도해 주세요."
    ),
    SELLER_PASSWORD_UNCHANGED(HttpStatus.BAD_REQUEST, "새 비밀번호가 현재 비밀번호와 같습니다."),
    SELLER_NOT_FOUND(HttpStatus.NOT_FOUND, "셀러를 찾을 수 없습니다.");

    private final HttpStatus status;
    private final String message;
}
