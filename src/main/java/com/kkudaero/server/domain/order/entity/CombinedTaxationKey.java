package com.kkudaero.server.domain.order.entity;

import java.time.LocalDate;

public record CombinedTaxationKey(String personalCustomsCode, String purchaseSource, LocalDate purchaseDate) {
}
