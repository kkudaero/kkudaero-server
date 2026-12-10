package com.kkudaero.server.domain.seller.dto;

import java.time.Instant;

import com.kkudaero.server.domain.seller.entity.LoginProvider;
import com.kkudaero.server.domain.seller.entity.Seller;
import io.swagger.v3.oas.annotations.media.Schema;

public record SellerResponse(
        @Schema(description = "셀러 ID") Long id,
        @Schema(description = "이메일. 카카오로 가입했고 카카오가 이메일을 주지 않았으면 null", nullable = true) String email,
        @Schema(description = "가입한 로그인 수단") LoginProvider loginProvider,
        @Schema(description = "화면에 보여 줄 이름. 입력하지 않았으면 null", nullable = true) String name,
        @Schema(description = "사업자 정보") SellerBusinessResponse business,
        @Schema(description = "가입 시각(UTC)") Instant createdAt
) {

    public static SellerResponse from(Seller seller) {
        return new SellerResponse(
                seller.getId(),
                seller.getEmail(),
                seller.getLoginProvider(),
                seller.getName(),
                SellerBusinessResponse.from(seller),
                seller.getCreatedAt()
        );
    }
}
