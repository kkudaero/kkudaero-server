package com.kkudaero.server.domain.notification.entity;

import java.time.LocalTime;

public record NotificationOptions(
        boolean isKakaoEnabled,
        String phoneNumber,
        boolean isEmailEnabled,
        boolean isArrivalEnabled,
        boolean isCustomsReleasedEnabled,
        boolean isCombinedTaxationEnabled,
        boolean isChecklistDeadlineEnabled,
        boolean isQuietHoursEnabled,
        LocalTime quietHoursStart,
        LocalTime quietHoursEnd
) {

    public static final NotificationOptions DEFAULT = new NotificationOptions(
            false,
            null,
            true,
            true,
            true,
            true,
            true,
            false,
            LocalTime.of(22, 0),
            LocalTime.of(8, 0)
    );

    public boolean isEnabled(NotificationSituation situation) {
        return switch (situation) {
            case ARRIVAL -> isArrivalEnabled;
            case CUSTOMS_RELEASED -> isCustomsReleasedEnabled;
            case COMBINED_TAXATION -> isCombinedTaxationEnabled;
        };
    }
}
