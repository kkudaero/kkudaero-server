package com.kkudaero.server.infra.kakao;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record KakaoErrorPayload(String error, @JsonProperty("error_code") String errorCode) {

    private static final String INVALID_GRANT = "invalid_grant";

    public boolean isInvalidGrant() {
        return INVALID_GRANT.equals(error);
    }
}
