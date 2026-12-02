package com.kkudaero.server.domain.seller.dto;

import java.time.Instant;

import com.kkudaero.server.global.security.AccessToken;
import io.swagger.v3.oas.annotations.media.Schema;

public record TokenResponse(
        @Schema(description = "Authorization 헤더에 Bearer로 넣을 토큰") String accessToken,
        @Schema(description = "액세스 토큰 만료 시각(UTC)") Instant expiresAt,
        @Schema(description = "액세스 토큰을 다시 받을 때 쓰는 토큰. 한 번 쓰면 새 값으로 바뀝니다.") String refreshToken,
        @Schema(description = "리프레시 토큰 만료 시각(UTC)") Instant refreshTokenExpiresAt
) {

    public static TokenResponse of(AccessToken accessToken, String refreshToken, Instant refreshTokenExpiresAt) {
        return new TokenResponse(accessToken.value(), accessToken.expiresAt(), refreshToken, refreshTokenExpiresAt);
    }
}
