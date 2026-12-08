package com.kkudaero.server.domain.notification.service;

import java.time.Clock;

import com.kkudaero.server.domain.notification.dto.NotificationSettingRequest;
import com.kkudaero.server.domain.notification.dto.NotificationSettingResponse;
import com.kkudaero.server.domain.notification.entity.NotificationOptions;
import com.kkudaero.server.domain.notification.entity.NotificationSetting;
import com.kkudaero.server.domain.notification.entity.NotificationSituation;
import com.kkudaero.server.domain.notification.error.NotificationErrorCode;
import com.kkudaero.server.domain.notification.repository.NotificationSettingRepository;
import com.kkudaero.server.global.error.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class NotificationSettingService {

    private final NotificationSettingRepository notificationSettingRepository;
    private final Clock clock;

    @Transactional(readOnly = true)
    public NotificationSettingResponse getNotificationSetting(Long sellerId) {
        return NotificationSettingResponse.from(findOptions(sellerId));
    }

    @Transactional(readOnly = true)
    public boolean isSituationEnabled(Long sellerId, NotificationSituation situation) {
        return findOptions(sellerId).isEnabled(situation);
    }

    @Transactional
    public NotificationSettingResponse updateNotificationSetting(Long sellerId, NotificationSettingRequest request) {
        NotificationOptions options = request.toOptions();
        if (options.isKakaoEnabled() && options.phoneNumber() == null) {
            throw new BusinessException(NotificationErrorCode.NOTIFICATION_PHONE_NUMBER_REQUIRED);
        }
        if (options.quietHoursStart().equals(options.quietHoursEnd())) {
            throw new BusinessException(NotificationErrorCode.NOTIFICATION_QUIET_HOURS_INVALID);
        }

        notificationSettingRepository.insertIfAbsent(sellerId, clock.instant());
        NotificationSetting setting = notificationSettingRepository.findBySellerId(sellerId)
                .orElseThrow(() -> new IllegalStateException("알림 설정 행을 만들지 못했습니다."));
        setting.changeOptions(options);
        return NotificationSettingResponse.from(setting.toOptions());
    }

    private NotificationOptions findOptions(Long sellerId) {
        return notificationSettingRepository.findBySellerId(sellerId)
                .map(NotificationSetting::toOptions)
                .orElse(NotificationOptions.DEFAULT);
    }
}
