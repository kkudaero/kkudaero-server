package com.kkudaero.server.domain.seller.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record KakaoLoginRequest(
        @Schema(description = "카카오 로그인 화면이 Redirect URI로 돌려준 인가 코드. 한 번만 쓸 수 있습니다.")
        @NotBlank @Size(max = CODE_MAX_LENGTH) String code,

        @Schema(description = "인가 코드를 받을 때 쓴 Redirect URI. 카카오에 등록한 값과 같아야 합니다.")
        @NotBlank @Size(max = REDIRECT_URI_MAX_LENGTH) String redirectUri
) {

    private static final int CODE_MAX_LENGTH = 512;
    private static final int REDIRECT_URI_MAX_LENGTH = 2000;
}
