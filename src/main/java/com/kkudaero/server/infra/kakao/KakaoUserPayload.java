package com.kkudaero.server.infra.kakao;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.util.StringUtils;

@JsonIgnoreProperties(ignoreUnknown = true)
public record KakaoUserPayload(Long id, @JsonProperty("kakao_account") Account kakaoAccount) {

    public KakaoUser toKakaoUser() {
        boolean hasVerifiedEmail = kakaoAccount != null && kakaoAccount.hasVerifiedEmail();
        return new KakaoUser(id, hasVerifiedEmail ? kakaoAccount.email() : null);
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Account(
            String email,
            @JsonProperty("is_email_valid") Boolean isEmailValid,
            @JsonProperty("is_email_verified") Boolean isEmailVerified
    ) {

        private boolean hasVerifiedEmail() {
            return StringUtils.hasText(email)
                    && Boolean.TRUE.equals(isEmailValid)
                    && Boolean.TRUE.equals(isEmailVerified);
        }
    }
}
