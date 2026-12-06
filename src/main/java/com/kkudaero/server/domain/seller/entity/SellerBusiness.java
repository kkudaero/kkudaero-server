package com.kkudaero.server.domain.seller.entity;

public record SellerBusiness(
        String businessName,
        String businessRegistrationNumber,
        String mailOrderSalesNumber,
        String ecommerceBusinessCode
) {
}
