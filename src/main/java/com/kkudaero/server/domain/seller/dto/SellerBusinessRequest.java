package com.kkudaero.server.domain.seller.dto;

import com.kkudaero.server.domain.seller.entity.Seller;
import com.kkudaero.server.domain.seller.entity.SellerBusiness;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@Schema(description = "네 항목을 한꺼번에 바꿉니다. 비우거나 뺀 항목은 지워집니다.")
public record SellerBusinessRequest(
        @Schema(description = "상호", example = "꾸대로상점", nullable = true)
        @Size(max = Seller.BUSINESS_NAME_MAX_LENGTH) String businessName,

        @Schema(description = "사업자등록번호. 숫자 10자리이고 하이픈은 있어도 됩니다.", example = "000-00-00000", nullable = true)
        @Pattern(regexp = BUSINESS_REGISTRATION_NUMBER_PATTERN, message = "숫자 10자리여야 합니다")
        String businessRegistrationNumber,

        @Schema(description = "통신판매업 신고번호", example = "2026-서울마포-0000", nullable = true)
        @Size(max = Seller.MAIL_ORDER_SALES_NUMBER_MAX_LENGTH) String mailOrderSalesNumber,

        @Schema(description = "관세청 전자상거래업자부호. 발급받지 않았으면 비웁니다.", nullable = true)
        @Size(max = Seller.ECOMMERCE_BUSINESS_CODE_MAX_LENGTH) String ecommerceBusinessCode
) {

    private static final String BUSINESS_REGISTRATION_NUMBER_PATTERN = "^\\d{3}-?\\d{2}-?\\d{5}$";
    private static final String HYPHEN = "-";

    public SellerBusinessRequest {
        businessName = normalize(businessName);
        businessRegistrationNumber = normalize(businessRegistrationNumber);
        mailOrderSalesNumber = normalize(mailOrderSalesNumber);
        ecommerceBusinessCode = normalize(ecommerceBusinessCode);
    }

    public SellerBusiness toBusiness() {
        return new SellerBusiness(
                businessName,
                businessRegistrationNumber == null ? null : businessRegistrationNumber.replace(HYPHEN, ""),
                mailOrderSalesNumber,
                ecommerceBusinessCode
        );
    }

    private static String normalize(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
