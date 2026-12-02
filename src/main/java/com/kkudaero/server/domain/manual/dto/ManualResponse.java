package com.kkudaero.server.domain.manual.dto;

import java.util.List;

import com.kkudaero.server.domain.manual.entity.Manual;
import com.kkudaero.server.domain.manual.entity.ManualSituation;
import io.swagger.v3.oas.annotations.media.Schema;

public record ManualResponse(
        @Schema(description = "상황") ManualSituation situation,
        @Schema(description = "상황 이름", example = "통관 보류") String title,
        @Schema(description = "한 줄 설명") String summary,
        @Schema(description = "셀러가 할 일. 순서대로 따릅니다.") List<String> steps,
        @Schema(description = "고객 안내 문구") List<CustomerNoticeResponse> customerNotices,
        @Schema(description = "참고한 공식 자료. 없으면 빈 배열") List<ManualSourceResponse> sources,
        @Schema(description = "검수를 마친 내용인지. false면 초안이라고 표시해야 합니다.") boolean isReviewed
) {

    public static ManualResponse from(Manual manual) {
        return new ManualResponse(
                manual.situation(),
                manual.title(),
                manual.summary(),
                manual.steps(),
                manual.customerNotices().stream().map(CustomerNoticeResponse::from).toList(),
                manual.sources().stream().map(ManualSourceResponse::from).toList(),
                manual.isReviewed()
        );
    }
}
