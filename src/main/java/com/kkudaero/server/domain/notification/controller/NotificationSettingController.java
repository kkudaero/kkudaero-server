package com.kkudaero.server.domain.notification.controller;

import com.kkudaero.server.domain.notification.dto.NotificationSettingRequest;
import com.kkudaero.server.domain.notification.dto.NotificationSettingResponse;
import com.kkudaero.server.domain.notification.service.NotificationSettingService;
import com.kkudaero.server.global.response.ApiResponse;
import com.kkudaero.server.global.security.SellerPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/sellers/me/notification-settings")
@RequiredArgsConstructor
@Tag(name = "NotificationSetting", description = "알림 설정")
public class NotificationSettingController {

    private final NotificationSettingService notificationSettingService;

    @GetMapping
    @Operation(summary = "알림 설정 조회", description = "내 알림 설정을 돌려줍니다. 저장한 적이 없으면 기본값을 돌려줍니다.")
    public ApiResponse<NotificationSettingResponse> getNotificationSetting(
            @AuthenticationPrincipal SellerPrincipal principal
    ) {
        return ApiResponse.success(notificationSettingService.getNotificationSetting(principal.sellerId()));
    }

    @PutMapping
    @Operation(
            summary = "알림 설정 저장",
            description = "알림 설정 전체를 한꺼번에 바꿉니다. 입항, 통관 완료·반출, 합산과세 주의 알림을 끄면 "
                    + "그 상황의 알림을 만들지 않습니다. 채널, 방해 금지 시간, 체크리스트 마감은 저장만 하고 아직 쓰지 않습니다. "
                    + "알림톡을 켜고 전화번호를 비우거나, 방해 금지 시작과 종료가 같으면 400을 돌려줍니다."
    )
    public ApiResponse<NotificationSettingResponse> updateNotificationSetting(
            @AuthenticationPrincipal SellerPrincipal principal,
            @Valid @RequestBody NotificationSettingRequest request
    ) {
        return ApiResponse.success(
                notificationSettingService.updateNotificationSetting(principal.sellerId(), request)
        );
    }
}
