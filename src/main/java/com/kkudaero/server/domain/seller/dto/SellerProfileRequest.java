package com.kkudaero.server.domain.seller.dto;

import com.kkudaero.server.domain.seller.entity.Seller;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

public record SellerProfileRequest(
        @Schema(description = "화면에 보여 줄 이름. 비우면 지웁니다.", example = "홍길동", nullable = true)
        @Size(max = Seller.NAME_MAX_LENGTH) String name
) {

    public SellerProfileRequest {
        name = name == null || name.isBlank() ? null : name.strip();
    }
}
