package com.kkudaero.server.domain.notification.entity;

import java.time.LocalTime;

import com.kkudaero.server.global.entity.BaseTimeEntity;
import com.kkudaero.server.global.util.EncryptedStringConverter;
import com.kkudaero.server.global.util.LocalTimeStringConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "notification_settings")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class NotificationSetting extends BaseTimeEntity {

    private static final int ENCRYPTED_COLUMN_LENGTH = 512;
    private static final int TIME_COLUMN_LENGTH = 5;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, updatable = false)
    private Long sellerId;

    @Column(nullable = false)
    private boolean isKakaoEnabled;

    @Convert(converter = EncryptedStringConverter.class)
    @Column(length = ENCRYPTED_COLUMN_LENGTH)
    private String phoneNumber;

    @Column(nullable = false)
    private boolean isEmailEnabled;

    @Column(nullable = false)
    private boolean isArrivalEnabled;

    @Column(nullable = false)
    private boolean isCustomsReleasedEnabled;

    @Column(nullable = false)
    private boolean isCombinedTaxationEnabled;

    @Column(nullable = false)
    private boolean isChecklistDeadlineEnabled;

    @Column(nullable = false)
    private boolean isQuietHoursEnabled;

    @Convert(converter = LocalTimeStringConverter.class)
    @Column(nullable = false, length = TIME_COLUMN_LENGTH)
    private LocalTime quietHoursStart;

    @Convert(converter = LocalTimeStringConverter.class)
    @Column(nullable = false, length = TIME_COLUMN_LENGTH)
    private LocalTime quietHoursEnd;

    public void changeOptions(NotificationOptions options) {
        this.isKakaoEnabled = options.isKakaoEnabled();
        this.phoneNumber = options.phoneNumber();
        this.isEmailEnabled = options.isEmailEnabled();
        this.isArrivalEnabled = options.isArrivalEnabled();
        this.isCustomsReleasedEnabled = options.isCustomsReleasedEnabled();
        this.isCombinedTaxationEnabled = options.isCombinedTaxationEnabled();
        this.isChecklistDeadlineEnabled = options.isChecklistDeadlineEnabled();
        this.isQuietHoursEnabled = options.isQuietHoursEnabled();
        this.quietHoursStart = options.quietHoursStart();
        this.quietHoursEnd = options.quietHoursEnd();
    }

    public NotificationOptions toOptions() {
        return new NotificationOptions(
                isKakaoEnabled,
                phoneNumber,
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
