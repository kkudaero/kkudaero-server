package com.kkudaero.server.infra.kakao;

public interface KakaoClient {

    KakaoUser getUser(String authorizationCode, String redirectUri);

    void unlink(long kakaoId);
}
