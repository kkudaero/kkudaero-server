package com.kkudaero.server.domain.notification.dto;

import java.time.LocalTime;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.kkudaero.server.domain.notification.entity.NotificationOptions;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "저장한 적이 없으면 기본값입니다. 채널과 방해 금지 시간은 저장만 하고 아직 발송에 쓰지 않습니다.")
public record NotificationSettingResponse(
        @Schema(description = "카카오 알림톡으로 받을지") boolean isKakaoEnabled,
        @Schema(description = "알림톡을 받을 휴대전화 번호. 하이픈 없는 숫자", nullable = true) String phoneNumber,
        @Schema(description = "이메일로 받을지") boolean isEmailEnabled,
        @Schema(description = "통관 보류 알림. 필수 알림이라 항상 true입니다.") boolean isCustomsHeldEnabled,
        @Schema(description = "입항 알림") boolean isArrivalEnabled,
        @Schema(description = "통관 완료·반출 알림") boolean isCustomsReleasedEnabled,
        @Schema(description = "합산과세 주의 알림") boolean isCombinedTaxationEnabled,
        @Schema(description = "체크리스트 마감 알림") boolean isChecklistDeadlineEnabled,
        @Schema(description = "방해 금지 시간을 쓸지") boolean isQuietHoursEnabled,

        @Schema(description = "방해 금지 시작 시각. 한국 시간 HH:mm", type = "string", example = "22:00")
        @JsonFormat(pattern = TIME_PATTERN) LocalTime quietHoursStart,

        @Schema(description = "방해 금지 종료 시각. 한국 시간 HH:mm", type = "string", example = "08:00")
        @JsonFormat(pattern = TIME_PATTERN) LocalTime quietHoursEnd
) {

    static final String TIME_PATTERN = "HH:mm";

    public static NotificationSettingResponse from(NotificationOptions options) {
        return new NotificationSettingResponse(
                options.isKakaoEnabled(),
                options.phoneNumber(),
                options.isEmailEnabled(),
                true,
                options.isArrivalEnabled(),
                options.isCustomsReleasedEnabled(),
                options.isCombinedTaxationEnabled(),
                options.isChecklistDeadlineEnabled(),
                options.isQuietHoursEnabled(),
                options.quietHoursStart(),
                options.quietHoursEnd()
        );
    }
}
