package com.kkudaero.server.domain.notification.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record NotificationReadAllResponse(
        @Schema(description = "이번 요청으로 읽음 처리한 알림 수. 읽지 않은 알림이 없었으면 0") int readCount
) {
}
