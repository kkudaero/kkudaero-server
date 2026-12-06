package com.kkudaero.server.support;

import java.util.HashMap;
import java.util.Map;

public final class NotificationSettingTestSupport {

    public static final String PATH = "/api/v1/sellers/me/notification-settings";
    public static final String PHONE_NUMBER = "01000000000";

    private NotificationSettingTestSupport() {
    }

    public static Map<String, Object> fullSetting() {
        Map<String, Object> setting = new HashMap<>();
        setting.put("isKakaoEnabled", true);
        setting.put("phoneNumber", PHONE_NUMBER);
        setting.put("isEmailEnabled", false);
        setting.put("isCustomsHeldEnabled", true);
        setting.put("isArrivalEnabled", false);
        setting.put("isCustomsReleasedEnabled", true);
        setting.put("isCombinedTaxationEnabled", false);
        setting.put("isChecklistDeadlineEnabled", true);
        setting.put("isQuietHoursEnabled", true);
        setting.put("quietHoursStart", "23:30");
        setting.put("quietHoursEnd", "07:00");
        return setting;
    }
}
