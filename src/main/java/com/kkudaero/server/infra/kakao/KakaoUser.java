package com.kkudaero.server.infra.kakao;

import java.util.Optional;

public record KakaoUser(long id, String verifiedEmail) {

    public Optional<String> findVerifiedEmail() {
        return Optional.ofNullable(verifiedEmail);
    }
}
