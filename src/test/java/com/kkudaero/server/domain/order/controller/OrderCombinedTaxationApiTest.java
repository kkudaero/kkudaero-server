package com.kkudaero.server.domain.order.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.HashMap;
import java.util.Map;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kkudaero.server.support.NotificationSettingTestSupport;
import com.kkudaero.server.support.SellerTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class OrderCombinedTaxationApiTest {

    private static final String ORDERS_PATH = "/api/v1/orders";
    private static final String ORDER_PATH = "/api/v1/orders/{orderId}";
    private static final String ORDER_STATUS_PATH = "/api/v1/orders/{orderId}/status";
    private static final String NOTIFICATIONS_PATH = "/api/v1/notifications";
    private static final String PRODUCT_NAME = "빈티지 카메라";
    private static final String PURCHASE_SOURCE = "메루카리";
    private static final String OVERSEAS_SELLER_NAME = "camera-shop-a";
    private static final String OTHER_OVERSEAS_SELLER_NAME = "camera-shop-b";
    private static final String PURCHASE_DATE = "2026-11-28";
    private static final String PERSONAL_CUSTOMS_CODE = "P123456789012";
    private static final String NOTIFICATION_TYPE = "COMBINED_TAXATION_WARNING";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private String accessToken;

    @BeforeEach
    void setUp() throws Exception {
        accessToken = SellerTestSupport.signUpAndLogin(mockMvc, objectMapper, "seller@example.com");
    }

    @Test
    void 수취인과_구매처와_구매일이_같은_주문을_또_등록하면_알림을_만든다() throws Exception {
        createOrder(accessToken, orderBody());
        expectNotificationCount(accessToken, 0);

        long secondOrderId = createOrder(accessToken, orderBody());

        perform(get(NOTIFICATIONS_PATH), accessToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.notifications.length()").value(1))
                .andExpect(jsonPath("$.data.notifications[0].type").value(NOTIFICATION_TYPE))
                .andExpect(jsonPath("$.data.notifications[0].orderId").value(secondOrderId))
                .andExpect(jsonPath("$.data.notifications[0].message").value(
                        "'빈티지 카메라' 주문과 수취인, 구매처, 구매일이 같은 주문이 1건 더 있습니다. "
                                + "해외 판매자까지 같으면 합산과세될 수 있으니 확인하세요."))
                .andExpect(jsonPath("$.data.unreadCount").value(1));
    }

    @Test
    void 같은_묶음에_주문이_늘_때마다_늘어난_건수로_알림을_만든다() throws Exception {
        createOrder(accessToken, orderBody());
        createOrder(accessToken, orderBody());
        createOrder(accessToken, orderBody());

        perform(get(NOTIFICATIONS_PATH), accessToken)
                .andExpect(jsonPath("$.data.notifications.length()").value(2))
                .andExpect(jsonPath("$.data.notifications[0].message").value(
                        "'빈티지 카메라' 주문과 수취인, 구매처, 구매일이 같은 주문이 2건 더 있습니다. "
                                + "해외 판매자까지 같으면 합산과세될 수 있으니 확인하세요."));
    }

    @ParameterizedTest
    @CsvSource({
            "purchaseDate, 2026-11-29",
            "purchaseSource, 야후옥션",
            "personalCustomsCode, P000000000000",
            "personalCustomsCode, ''"
    })
    void 수취인이나_구매처나_구매일이_다르면_알림을_만들지_않는다(String field, String value) throws Exception {
        createOrder(accessToken, orderBody());
        Map<String, Object> different = orderBody();
        different.put(field, value);

        createOrder(accessToken, different);

        expectNotificationCount(accessToken, 0);
    }

    @Test
    void 개인통관고유부호가_둘_다_없으면_알림을_만들지_않는다() throws Exception {
        Map<String, Object> withoutCode = orderBody();
        withoutCode.remove("personalCustomsCode");

        createOrder(accessToken, withoutCode);
        createOrder(accessToken, withoutCode);

        expectNotificationCount(accessToken, 0);
    }

    @Test
    void 취소한_주문은_합산_대상으로_보지_않는다() throws Exception {
        long canceledOrderId = createOrder(accessToken, orderBody());
        perform(patch(ORDER_STATUS_PATH, canceledOrderId), accessToken, Map.of("status", "CANCELED"))
                .andExpect(status().isOk());

        createOrder(accessToken, orderBody());

        expectNotificationCount(accessToken, 0);
    }

    @Test
    void 주문을_고쳐서_같은_묶음이_되면_알림을_만들고_그대로면_만들지_않는다() throws Exception {
        createOrder(accessToken, orderBody());
        Map<String, Object> other = orderBody();
        other.put("purchaseDate", "2026-11-29");
        long otherOrderId = createOrder(accessToken, other);

        other.put("memo", "메모만 수정");
        perform(put(ORDER_PATH, otherOrderId), accessToken, other).andExpect(status().isOk());
        expectNotificationCount(accessToken, 0);

        other.put("purchaseDate", PURCHASE_DATE);
        perform(put(ORDER_PATH, otherOrderId), accessToken, other).andExpect(status().isOk());
        perform(get(NOTIFICATIONS_PATH), accessToken)
                .andExpect(jsonPath("$.data.notifications.length()").value(1))
                .andExpect(jsonPath("$.data.notifications[0].orderId").value(otherOrderId));

        other.put("memo", "묶인 뒤 메모 수정");
        perform(put(ORDER_PATH, otherOrderId), accessToken, other).andExpect(status().isOk());
        expectNotificationCount(accessToken, 1);
    }

    @Test
    void 해외_판매자까지_같으면_판매자가_같다고_알린다() throws Exception {
        createOrder(accessToken, orderBody(OVERSEAS_SELLER_NAME));
        createOrder(accessToken, orderBody(OTHER_OVERSEAS_SELLER_NAME));
        createOrder(accessToken, orderBody());

        createOrder(accessToken, orderBody(OVERSEAS_SELLER_NAME));

        perform(get(NOTIFICATIONS_PATH), accessToken)
                .andExpect(jsonPath("$.data.notifications[0].message").value(
                        "'빈티지 카메라' 주문과 수취인, 해외 판매자, 구매일이 같은 주문이 1건 더 있습니다. "
                                + "합산과세될 수 있으니 확인하세요."));
    }

    @Test
    void 해외_판매자가_서로_다르면_알림을_만들지_않는다() throws Exception {
        createOrder(accessToken, orderBody(OVERSEAS_SELLER_NAME));

        createOrder(accessToken, orderBody(OTHER_OVERSEAS_SELLER_NAME));

        expectNotificationCount(accessToken, 0);
    }

    @Test
    void 해외_판매자가_한쪽만_있으면_구매처로_묶어_알린다() throws Exception {
        createOrder(accessToken, orderBody(OVERSEAS_SELLER_NAME));

        createOrder(accessToken, orderBody());

        perform(get(NOTIFICATIONS_PATH), accessToken)
                .andExpect(jsonPath("$.data.notifications.length()").value(1))
                .andExpect(jsonPath("$.data.notifications[0].message").value(
                        "'빈티지 카메라' 주문과 수취인, 구매처, 구매일이 같은 주문이 1건 더 있습니다. "
                                + "해외 판매자까지 같으면 합산과세될 수 있으니 확인하세요."));
    }

    @Test
    void 해외_판매자를_고쳐서_같은_판매자가_되면_다시_알린다() throws Exception {
        createOrder(accessToken, orderBody(OVERSEAS_SELLER_NAME));
        Map<String, Object> other = orderBody(OTHER_OVERSEAS_SELLER_NAME);
        long otherOrderId = createOrder(accessToken, other);
        expectNotificationCount(accessToken, 0);

        other.put("overseasSellerName", OVERSEAS_SELLER_NAME);
        perform(put(ORDER_PATH, otherOrderId), accessToken, other)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.overseasSellerName").value(OVERSEAS_SELLER_NAME));

        perform(get(NOTIFICATIONS_PATH), accessToken)
                .andExpect(jsonPath("$.data.notifications.length()").value(1))
                .andExpect(jsonPath("$.data.notifications[0].orderId").value(otherOrderId));
    }

    @Test
    void 주문을_고쳐서_다른_묶음으로_옮기면_다시_알린다() throws Exception {
        Map<String, Object> otherDate = orderBody();
        otherDate.put("purchaseDate", "2026-11-29");
        createOrder(accessToken, orderBody());
        createOrder(accessToken, otherDate);
        Map<String, Object> moving = orderBody();
        long movingOrderId = createOrder(accessToken, moving);
        expectNotificationCount(accessToken, 1);

        moving.put("purchaseDate", "2026-11-29");
        perform(put(ORDER_PATH, movingOrderId), accessToken, moving).andExpect(status().isOk());

        expectNotificationCount(accessToken, 2);
    }

    @Test
    void 합산과세_주의_알림을_끄면_만들지_않는다() throws Exception {
        Map<String, Object> setting = NotificationSettingTestSupport.fullSetting();
        setting.put("isCombinedTaxationEnabled", false);
        perform(put(NotificationSettingTestSupport.PATH), accessToken, setting).andExpect(status().isOk());

        createOrder(accessToken, orderBody());
        createOrder(accessToken, orderBody());

        expectNotificationCount(accessToken, 0);
    }

    @Test
    void 다른_셀러의_주문과는_묶지_않는다() throws Exception {
        String otherAccessToken = SellerTestSupport.signUpAndLogin(mockMvc, objectMapper, "other@example.com");
        createOrder(otherAccessToken, orderBody());

        createOrder(accessToken, orderBody());

        expectNotificationCount(accessToken, 0);
        expectNotificationCount(otherAccessToken, 0);
    }

    private void expectNotificationCount(String token, int count) throws Exception {
        perform(get(NOTIFICATIONS_PATH), token)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.notifications.length()").value(count));
    }

    private long createOrder(String token, Map<String, Object> body) throws Exception {
        String response = perform(post(ORDERS_PATH), token, body)
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return objectMapper.readTree(response).at("/data/id").asLong();
    }

    private ResultActions perform(MockHttpServletRequestBuilder request, String token) throws Exception {
        return mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION, SellerTestSupport.BEARER_PREFIX + token));
    }

    private ResultActions perform(
            MockHttpServletRequestBuilder request,
            String token,
            Map<String, Object> body
    ) throws Exception {
        return perform(
                request.contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body)),
                token
        );
    }

    private Map<String, Object> orderBody(String overseasSellerName) {
        Map<String, Object> body = orderBody();
        body.put("overseasSellerName", overseasSellerName);
        return body;
    }

    private Map<String, Object> orderBody() {
        Map<String, Object> body = new HashMap<>();
        body.put("productName", PRODUCT_NAME);
        body.put("purchaseSource", PURCHASE_SOURCE);
        body.put("purchaseDate", PURCHASE_DATE);
        body.put("itemPriceJpy", 21000);
        body.put("localShippingFeeJpy", 800);
        body.put("personalCustomsCode", PERSONAL_CUSTOMS_CODE);
        return body;
    }
}
