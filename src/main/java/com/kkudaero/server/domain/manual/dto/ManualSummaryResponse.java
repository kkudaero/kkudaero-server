package com.kkudaero.server.domain.manual.dto;

import com.kkudaero.server.domain.manual.entity.Manual;
import com.kkudaero.server.domain.manual.entity.ManualSituation;
import io.swagger.v3.oas.annotations.media.Schema;

public record ManualSummaryResponse(
        @Schema(description = "상황") ManualSituation situation,
        @Schema(description = "상황 이름", example = "통관 보류") String title,
        @Schema(description = "한 줄 설명") String summary,
        @Schema(description = "검수를 마친 내용인지. false면 초안이라고 표시해야 합니다.") boolean isReviewed
) {

    public static ManualSummaryResponse from(Manual manual) {
        return new ManualSummaryResponse(manual.situation(), manual.title(), manual.summary(), manual.isReviewed());
    }
}
