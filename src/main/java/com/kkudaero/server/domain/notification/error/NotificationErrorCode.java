package com.kkudaero.server.domain.notification.error;

import com.kkudaero.server.global.error.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum NotificationErrorCode implements ErrorCode {

    NOTIFICATION_NOT_FOUND(HttpStatus.NOT_FOUND, "알림을 찾을 수 없습니다."),
    NOTIFICATION_PHONE_NUMBER_REQUIRED(HttpStatus.BAD_REQUEST, "알림톡을 받으려면 휴대전화 번호가 필요합니다."),
    NOTIFICATION_QUIET_HOURS_INVALID(HttpStatus.BAD_REQUEST, "방해 금지 시작 시각과 종료 시각이 같습니다.");

    private final HttpStatus status;
    private final String message;
}
