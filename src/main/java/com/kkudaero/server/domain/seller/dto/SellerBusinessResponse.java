package com.kkudaero.server.domain.seller.dto;

import com.kkudaero.server.domain.seller.entity.Seller;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "입력하지 않은 항목은 null입니다. 가리지 않은 원래 값이니 화면에서 가려서 보여 줍니다.")
public record SellerBusinessResponse(
        @Schema(description = "상호", nullable = true) String businessName,
        @Schema(description = "사업자등록번호. 하이픈 없는 숫자 10자리", nullable = true) String businessRegistrationNumber,
        @Schema(description = "통신판매업 신고번호", nullable = true) String mailOrderSalesNumber,
        @Schema(description = "관세청 전자상거래업자부호. null이면 아직 발급받지 않은 것입니다.", nullable = true)
        String ecommerceBusinessCode
) {

    public static SellerBusinessResponse from(Seller seller) {
        return new SellerBusinessResponse(
                seller.getBusinessName(),
                seller.getBusinessRegistrationNumber(),
                seller.getMailOrderSalesNumber(),
                seller.getEcommerceBusinessCode()
        );
    }
}
