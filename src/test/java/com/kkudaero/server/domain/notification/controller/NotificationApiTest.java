package com.kkudaero.server.domain.notification.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kkudaero.server.domain.notification.entity.NotificationType;
import com.kkudaero.server.domain.notification.error.NotificationErrorCode;
import com.kkudaero.server.domain.notification.service.NotificationService;
import com.kkudaero.server.global.error.GlobalErrorCode;
import com.kkudaero.server.support.SellerTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class NotificationApiTest {

    private static final String NOTIFICATIONS_PATH = "/api/v1/notifications";
    private static final String NOTIFICATION_PATH = "/api/v1/notifications/{notificationId}";
    private static final String READ_ALL_PATH = "/api/v1/notifications/read-all";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private NotificationService notificationService;

    private String accessToken;
    private long sellerId;

    @BeforeEach
    void setUp() throws Exception {
        accessToken = SellerTestSupport.signUpAndLogin(mockMvc, objectMapper, "seller@example.com");
        sellerId = SellerTestSupport.getSellerId(mockMvc, objectMapper, accessToken);
    }

    @Test
    void 알림은_최근_순으로_나오고_페이지로_나눈다() throws Exception {
        createNotification("첫 번째 알림");
        createNotification("두 번째 알림");

        getNotifications(accessToken, "1")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.notifications.length()").value(1))
                .andExpect(jsonPath("$.data.notifications[0].message").value("두 번째 알림"))
                .andExpect(jsonPath("$.data.unreadCount").value(2))
                .andExpect(jsonPath("$.data.page").value(0))
                .andExpect(jsonPath("$.data.hasNext").value(true));
    }

    @Test
    void 알림을_읽음으로_표시하고_되돌릴_수_있다() throws Exception {
        createNotification("알림");
        long notificationId = firstNotificationId(accessToken);

        updateRead(accessToken, notificationId, true)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isRead").value(true))
                .andExpect(jsonPath("$.data.readAt").exists());
        getNotifications(accessToken, "20").andExpect(jsonPath("$.data.unreadCount").value(0));

        updateRead(accessToken, notificationId, false)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isRead").value(false))
                .andExpect(jsonPath("$.data.readAt").doesNotExist());
        getNotifications(accessToken, "20").andExpect(jsonPath("$.data.unreadCount").value(1));
    }

    @Test
    void 다른_셀러의_알림은_보이지_않고_읽음_표시하면_404를_받는다() throws Exception {
        createNotification("알림");
        long notificationId = firstNotificationId(accessToken);
        String otherAccessToken = SellerTestSupport.signUpAndLogin(mockMvc, objectMapper, "other@example.com");

        getNotifications(otherAccessToken, "20")
                .andExpect(jsonPath("$.data.notifications.length()").value(0))
                .andExpect(jsonPath("$.data.unreadCount").value(0));
        updateRead(otherAccessToken, notificationId, true)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(NotificationErrorCode.NOTIFICATION_NOT_FOUND.name()));
        getNotifications(accessToken, "20").andExpect(jsonPath("$.data.unreadCount").value(1));
    }

    @Test
    void 모두_읽음으로_표시하면_읽지_않은_알림만_바뀌고_이미_읽은_시각은_그대로다() throws Exception {
        createNotification("먼저 읽은 알림");
        long readNotificationId = firstNotificationId(accessToken);
        String readBody = updateRead(accessToken, readNotificationId, true)
                .andReturn()
                .getResponse()
                .getContentAsString();
        String readAt = objectMapper.readTree(readBody).at("/data/readAt").asText();
        createNotification("두 번째 알림");
        createNotification("세 번째 알림");

        readAll(accessToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.readCount").value(2));

        getNotifications(accessToken, "20")
                .andExpect(jsonPath("$.data.unreadCount").value(0))
                .andExpect(jsonPath("$.data.notifications[?(@.isRead == false)]").isEmpty())
                .andExpect(jsonPath("$.data.notifications[0].readAt").exists())
                .andExpect(jsonPath("$.data.notifications[2].id").value(readNotificationId))
                .andExpect(jsonPath("$.data.notifications[2].readAt").value(readAt));
    }

    @Test
    void 읽지_않은_알림이_없어도_모두_읽음은_성공하고_다시_불러도_결과가_같다() throws Exception {
        readAll(accessToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.readCount").value(0));
        createNotification("알림");

        readAll(accessToken).andExpect(jsonPath("$.data.readCount").value(1));
        readAll(accessToken).andExpect(jsonPath("$.data.readCount").value(0));

        getNotifications(accessToken, "20").andExpect(jsonPath("$.data.unreadCount").value(0));
    }

    @Test
    void 모두_읽음은_다른_셀러의_알림을_바꾸지_않는다() throws Exception {
        createNotification("내 알림");
        String otherAccessToken = SellerTestSupport.signUpAndLogin(mockMvc, objectMapper, "other@example.com");

        readAll(otherAccessToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.readCount").value(0));

        getNotifications(accessToken, "20").andExpect(jsonPath("$.data.unreadCount").value(1));
    }

    @Test
    void 토큰_없이_모두_읽음을_부르면_401을_받는다() throws Exception {
        mockMvc.perform(post(READ_ALL_PATH))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(GlobalErrorCode.UNAUTHORIZED.name()));
    }

    @Test
    void 빈_요청이나_범위를_벗어난_페이지_크기는_400을_받는다() throws Exception {
        createNotification("알림");
        long notificationId = firstNotificationId(accessToken);

        mockMvc.perform(patch(NOTIFICATION_PATH, notificationId)
                        .header(HttpHeaders.AUTHORIZATION, SellerTestSupport.BEARER_PREFIX + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
        getNotifications(accessToken, "101")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(GlobalErrorCode.INVALID_REQUEST.name()));
    }

    @Test
    void 토큰_없이_조회하면_401을_받는다() throws Exception {
        mockMvc.perform(get(NOTIFICATIONS_PATH))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(GlobalErrorCode.UNAUTHORIZED.name()));
    }

    private void createNotification(String message) {
        notificationService.createNotification(sellerId, null, NotificationType.CUSTOMS_STATUS_CHANGED, message);
    }

    private long firstNotificationId(String token) throws Exception {
        String body = getNotifications(token, "20").andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).at("/data/notifications/0/id").asLong();
    }

    private ResultActions getNotifications(String token, String size) throws Exception {
        return mockMvc.perform(get(NOTIFICATIONS_PATH)
                .param("size", size)
                .header(HttpHeaders.AUTHORIZATION, SellerTestSupport.BEARER_PREFIX + token));
    }

    private ResultActions readAll(String token) throws Exception {
        return mockMvc.perform(post(READ_ALL_PATH)
                .header(HttpHeaders.AUTHORIZATION, SellerTestSupport.BEARER_PREFIX + token));
    }

    private ResultActions updateRead(String token, long notificationId, boolean isRead) throws Exception {
        return mockMvc.perform(patch(NOTIFICATION_PATH, notificationId)
                .header(HttpHeaders.AUTHORIZATION, SellerTestSupport.BEARER_PREFIX + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("isRead", isRead))));
    }
}
