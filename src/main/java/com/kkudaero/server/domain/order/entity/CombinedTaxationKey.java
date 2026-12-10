package com.kkudaero.server.domain.order.entity;

import java.time.LocalDate;

public record CombinedTaxationKey(
        String personalCustomsCode,
        String purchaseSource,
        LocalDate purchaseDate,
        String overseasSellerName
) {

    public boolean isSameSupplier(CombinedTaxationKey other) {
        return isSamePurchase(other)
                && overseasSellerName != null
                && overseasSellerName.equals(other.overseasSellerName);
    }

    public boolean isPossiblySameSupplier(CombinedTaxationKey other) {
        return isSamePurchase(other) && (overseasSellerName == null || other.overseasSellerName == null);
    }

    private boolean isSamePurchase(CombinedTaxationKey other) {
        return personalCustomsCode.equals(other.personalCustomsCode)
                && purchaseSource.equals(other.purchaseSource)
                && purchaseDate.equals(other.purchaseDate);
    }
}
