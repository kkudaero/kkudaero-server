package com.kkudaero.server.domain.seller.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record RefreshTokenRequest(
        @Schema(description = "로그인이나 재발급 때 받은 리프레시 토큰")
        @NotBlank String refreshToken
) {
}
