package com.kkudaero.server.domain.notification.repository;

import java.time.Instant;
import java.util.Optional;

import com.kkudaero.server.domain.notification.entity.NotificationSetting;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationSettingRepository extends JpaRepository<NotificationSetting, Long> {

    Optional<NotificationSetting> findBySellerId(Long sellerId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(
            value = "insert into notification_settings (seller_id, created_at, updated_at) "
                    + "values (:sellerId, :now, :now) on conflict do nothing",
            nativeQuery = true
    )
    void insertIfAbsent(@Param("sellerId") Long sellerId, @Param("now") Instant now);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from NotificationSetting e where e.sellerId = :sellerId")
    void deleteBySellerId(@Param("sellerId") Long sellerId);
}
