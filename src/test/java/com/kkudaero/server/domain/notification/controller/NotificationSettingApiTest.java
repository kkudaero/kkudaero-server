package com.kkudaero.server.domain.notification.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kkudaero.server.domain.notification.error.NotificationErrorCode;
import com.kkudaero.server.global.error.GlobalErrorCode;
import com.kkudaero.server.support.NotificationSettingTestSupport;
import com.kkudaero.server.support.SellerTestSupport;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class NotificationSettingApiTest {

    private static final String PATH = NotificationSettingTestSupport.PATH;
    private static final String PHONE_NUMBER = NotificationSettingTestSupport.PHONE_NUMBER;
    private static final String ENCRYPTED_PREFIX = "v1:";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private EntityManager entityManager;

    private String accessToken;
    private long sellerId;

    @BeforeEach
    void setUp() throws Exception {
        accessToken = SellerTestSupport.signUpAndLogin(mockMvc, objectMapper, "seller@example.com");
        sellerId = SellerTestSupport.getSellerId(mockMvc, objectMapper, accessToken);
    }

    @Test
    void 저장한_적이_없으면_기본값을_받는다() throws Exception {
        authorized(get(PATH), accessToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isKakaoEnabled").value(false))
                .andExpect(jsonPath("$.data.phoneNumber").value((Object) null))
                .andExpect(jsonPath("$.data.isEmailEnabled").value(true))
                .andExpect(jsonPath("$.data.isCustomsHeldEnabled").value(true))
                .andExpect(jsonPath("$.data.isArrivalEnabled").value(true))
                .andExpect(jsonPath("$.data.isCustomsReleasedEnabled").value(true))
                .andExpect(jsonPath("$.data.isCombinedTaxationEnabled").value(true))
                .andExpect(jsonPath("$.data.isChecklistDeadlineEnabled").value(true))
                .andExpect(jsonPath("$.data.isQuietHoursEnabled").value(false))
                .andExpect(jsonPath("$.data.quietHoursStart").value("22:00"))
                .andExpect(jsonPath("$.data.quietHoursEnd").value("08:00"));
    }

    @Test
    void 저장하면_보낸_값이_그대로_조회된다() throws Exception {
        Map<String, Object> setting = NotificationSettingTestSupport.fullSetting();
        setting.put("phoneNumber", " 010-0000-0000 ");

        update(accessToken, setting).andExpect(status().isOk());
        entityManager.flush();
        entityManager.clear();

        authorized(get(PATH), accessToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isKakaoEnabled").value(true))
                .andExpect(jsonPath("$.data.phoneNumber").value(PHONE_NUMBER))
                .andExpect(jsonPath("$.data.isEmailEnabled").value(false))
                .andExpect(jsonPath("$.data.isCustomsHeldEnabled").value(true))
                .andExpect(jsonPath("$.data.isArrivalEnabled").value(false))
                .andExpect(jsonPath("$.data.isCustomsReleasedEnabled").value(true))
                .andExpect(jsonPath("$.data.isCombinedTaxationEnabled").value(false))
                .andExpect(jsonPath("$.data.isChecklistDeadlineEnabled").value(true))
                .andExpect(jsonPath("$.data.isQuietHoursEnabled").value(true))
                .andExpect(jsonPath("$.data.quietHoursStart").value("23:30"))
                .andExpect(jsonPath("$.data.quietHoursEnd").value("07:00"));
    }

    @Test
    void 다시_저장하면_행을_늘리지_않고_덮어쓴다() throws Exception {
        Map<String, Object> setting = NotificationSettingTestSupport.fullSetting();
        update(accessToken, setting).andExpect(status().isOk());

        setting.put("isKakaoEnabled", false);
        setting.put("phoneNumber", " ");
        setting.put("isArrivalEnabled", true);
        update(accessToken, setting)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isKakaoEnabled").value(false))
                .andExpect(jsonPath("$.data.phoneNumber").value((Object) null))
                .andExpect(jsonPath("$.data.isArrivalEnabled").value(true));
        entityManager.flush();

        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM notification_settings WHERE seller_id = ?", Integer.class, sellerId)).isOne();
    }

    @Test
    void 전화번호는_암호문으로_저장되고_시각은_보낸_그대로_저장된다() throws Exception {
        update(accessToken, NotificationSettingTestSupport.fullSetting()).andExpect(status().isOk());
        entityManager.flush();

        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT phone_number, quiet_hours_start FROM notification_settings WHERE seller_id = ?",
                sellerId
        );

        assertThat(row.get("phone_number").toString()).startsWith(ENCRYPTED_PREFIX).doesNotContain(PHONE_NUMBER);
        assertThat(row.get("quiet_hours_start")).isEqualTo("23:30");
    }

    @Test
    void 통관_보류_알림을_끄면_400을_받는다() throws Exception {
        Map<String, Object> setting = NotificationSettingTestSupport.fullSetting();
        setting.put("isCustomsHeldEnabled", false);

        update(accessToken, setting)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(GlobalErrorCode.INVALID_REQUEST.name()));
    }

    @Test
    void 알림톡을_켜고_전화번호를_비우면_400을_받는다() throws Exception {
        Map<String, Object> setting = NotificationSettingTestSupport.fullSetting();
        setting.put("phoneNumber", null);

        update(accessToken, setting)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(NotificationErrorCode.NOTIFICATION_PHONE_NUMBER_REQUIRED.name()));
    }

    @Test
    void 알림톡을_꺼도_전화번호는_저장할_수_있다() throws Exception {
        Map<String, Object> setting = NotificationSettingTestSupport.fullSetting();
        setting.put("isKakaoEnabled", false);

        update(accessToken, setting)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.phoneNumber").value(PHONE_NUMBER));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0100000000a", "02-000-0000", "010-00-0000", "010 0000 0000", "0100000000000"})
    void 휴대전화_번호_형식이_아니면_400을_받는다(String phoneNumber) throws Exception {
        Map<String, Object> setting = NotificationSettingTestSupport.fullSetting();
        setting.put("phoneNumber", phoneNumber);

        update(accessToken, setting)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(GlobalErrorCode.INVALID_REQUEST.name()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"24:00", "7:00", "07:00:00", "오전 7시"})
    void 시각이_HH_mm_형식이_아니면_400을_받는다(String time) throws Exception {
        Map<String, Object> setting = NotificationSettingTestSupport.fullSetting();
        setting.put("quietHoursEnd", time);

        update(accessToken, setting)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(GlobalErrorCode.INVALID_REQUEST.name()));
    }

    @Test
    void 방해_금지_시작과_종료가_같으면_400을_받는다() throws Exception {
        Map<String, Object> setting = NotificationSettingTestSupport.fullSetting();
        setting.put("quietHoursEnd", setting.get("quietHoursStart"));

        update(accessToken, setting)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(NotificationErrorCode.NOTIFICATION_QUIET_HOURS_INVALID.name()));
    }

    @Test
    void 빠진_항목이_있으면_400을_받는다() throws Exception {
        Map<String, Object> setting = NotificationSettingTestSupport.fullSetting();
        setting.remove("isEmailEnabled");

        update(accessToken, setting)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(GlobalErrorCode.INVALID_REQUEST.name()));
    }

    @Test
    void 다른_셀러의_알림_설정은_바뀌지_않는다() throws Exception {
        String otherAccessToken = SellerTestSupport.signUpAndLogin(mockMvc, objectMapper, "other@example.com");

        update(accessToken, NotificationSettingTestSupport.fullSetting()).andExpect(status().isOk());

        authorized(get(PATH), otherAccessToken)
                .andExpect(jsonPath("$.data.isKakaoEnabled").value(false))
                .andExpect(jsonPath("$.data.phoneNumber").value((Object) null))
                .andExpect(jsonPath("$.data.isArrivalEnabled").value(true));
    }

    @Test
    void 토큰_없이는_알림_설정을_보거나_바꿀_수_없다() throws Exception {
        mockMvc.perform(get(PATH)).andExpect(status().isUnauthorized());
        mockMvc.perform(put(PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(NotificationSettingTestSupport.fullSetting())))
                .andExpect(status().isUnauthorized());
    }

    private ResultActions update(String token, Map<String, Object> setting) throws Exception {
        return authorized(
                put(PATH).contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(setting)),
                token
        );
    }

    private ResultActions authorized(MockHttpServletRequestBuilder request, String token) throws Exception {
        return mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION, SellerTestSupport.BEARER_PREFIX + token));
    }
}
