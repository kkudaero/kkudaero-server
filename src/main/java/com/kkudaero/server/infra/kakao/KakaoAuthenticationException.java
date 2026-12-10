package com.kkudaero.server.infra.kakao;

public final class KakaoAuthenticationException extends RuntimeException {

    public KakaoAuthenticationException(String message) {
        super(message);
    }
}
