package com.kkudaero.server.domain.manual.dto;

import com.kkudaero.server.domain.manual.entity.CustomerNotice;
import io.swagger.v3.oas.annotations.media.Schema;

public record CustomerNoticeResponse(
        @Schema(description = "문구를 쓰는 때", example = "보류를 처음 알릴 때") String title,
        @Schema(description = "고객에게 보낼 문구. {상품명}처럼 중괄호로 묶인 부분은 셀러가 바꿔 씁니다.") String body
) {

    public static CustomerNoticeResponse from(CustomerNotice notice) {
        return new CustomerNoticeResponse(notice.title(), notice.body());
    }
}
