package com.kkudaero.server.domain.manual.dto;

import com.kkudaero.server.domain.manual.entity.ManualSource;
import io.swagger.v3.oas.annotations.media.Schema;

public record ManualSourceResponse(
        @Schema(description = "자료 이름", example = "관세청 UNIPASS") String name,
        @Schema(description = "자료 주소") String url
) {

    public static ManualSourceResponse from(ManualSource source) {
        return new ManualSourceResponse(source.name(), source.url());
    }
}
