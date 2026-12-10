package com.kkudaero.server.infra.kakao;

public final class KakaoUnavailableException extends RuntimeException {

    public KakaoUnavailableException(String message) {
        super(message);
    }
}
