package com.kkudaero.server.domain.notification.dto;

import java.time.LocalTime;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.OptBoolean;
import com.kkudaero.server.domain.notification.entity.NotificationOptions;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

@Schema(description = "알림 설정 전체를 한꺼번에 바꿉니다.")
public record NotificationSettingRequest(
        @Schema(description = "카카오 알림톡으로 받을지. true면 phoneNumber가 있어야 합니다.")
        @NotNull Boolean isKakaoEnabled,

        @Schema(
                description = "알림톡을 받을 휴대전화 번호. 하이픈은 있어도 됩니다. 비우면 지워집니다.",
                example = "010-0000-0000",
                nullable = true
        )
        @Pattern(regexp = PHONE_NUMBER_PATTERN, message = "휴대전화 번호 형식이어야 합니다")
        String phoneNumber,

        @Schema(description = "이메일로 받을지")
        @NotNull Boolean isEmailEnabled,

        @Schema(description = "통관 보류 알림. 필수 알림이라 true만 보낼 수 있습니다.")
        @NotNull @AssertTrue(message = "통관 보류 알림은 끌 수 없습니다") Boolean isCustomsHeldEnabled,

        @Schema(description = "입항 알림")
        @NotNull Boolean isArrivalEnabled,

        @Schema(description = "통관 완료·반출 알림")
        @NotNull Boolean isCustomsReleasedEnabled,

        @Schema(description = "합산과세 주의 알림")
        @NotNull Boolean isCombinedTaxationEnabled,

        @Schema(description = "체크리스트 마감 알림")
        @NotNull Boolean isChecklistDeadlineEnabled,

        @Schema(description = "방해 금지 시간을 쓸지")
        @NotNull Boolean isQuietHoursEnabled,

        @Schema(description = "방해 금지 시작 시각. 한국 시간 HH:mm", type = "string", example = "22:00")
        @JsonFormat(pattern = NotificationSettingResponse.TIME_PATTERN, lenient = OptBoolean.FALSE)
        @NotNull LocalTime quietHoursStart,

        @Schema(description = "방해 금지 종료 시각. 한국 시간 HH:mm. 시작보다 이르면 다음 날로 봅니다.", type = "string", example = "08:00")
        @JsonFormat(pattern = NotificationSettingResponse.TIME_PATTERN, lenient = OptBoolean.FALSE)
        @NotNull LocalTime quietHoursEnd
) {

    private static final String PHONE_NUMBER_PATTERN = "^01[016789]-?\\d{3,4}-?\\d{4}$";
    private static final String HYPHEN = "-";

    public NotificationSettingRequest {
        phoneNumber = phoneNumber == null || phoneNumber.isBlank() ? null : phoneNumber.strip();
    }

    public NotificationOptions toOptions() {
        return new NotificationOptions(
                isKakaoEnabled,
                phoneNumber == null ? null : phoneNumber.replace(HYPHEN, ""),
                isEmailEnabled,
                isArrivalEnabled,
                isCustomsReleasedEnabled,
                isCombinedTaxationEnabled,
                isChecklistDeadlineEnabled,
                isQuietHoursEnabled,
                quietHoursStart,
                quietHoursEnd
        );
    }
}
