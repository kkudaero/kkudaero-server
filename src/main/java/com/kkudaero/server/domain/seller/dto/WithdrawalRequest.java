package com.kkudaero.server.domain.seller.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record WithdrawalRequest(
        @Schema(description = "본인 확인용 현재 비밀번호. 카카오로 가입한 계정은 보내지 않습니다.", nullable = true)
        String password
) {
}
