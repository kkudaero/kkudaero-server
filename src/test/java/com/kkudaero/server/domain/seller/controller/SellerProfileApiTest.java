package com.kkudaero.server.domain.seller.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.HashMap;
import java.util.Map;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kkudaero.server.global.error.GlobalErrorCode;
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
class SellerProfileApiTest {

    private static final String ME_PATH = "/api/v1/sellers/me";
    private static final String PROFILE_PATH = "/api/v1/sellers/me/profile";
    private static final String BUSINESS_PATH = "/api/v1/sellers/me/business";
    private static final String NAME = "홍길동";
    private static final String BUSINESS_NAME = "꾸대로상점";
    private static final String BUSINESS_REGISTRATION_NUMBER = "0000000000";
    private static final String MAIL_ORDER_SALES_NUMBER = "2026-서울마포-0000";
    private static final String ECOMMERCE_BUSINESS_CODE = "TEST-CODE-0000";
    private static final String ENCRYPTED_PREFIX = "v1:";
    private static final int NAME_MAX_LENGTH = 50;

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
    void 가입_직후에는_이름과_사업자_정보가_모두_비어_있다() throws Exception {
        authorized(get(ME_PATH), accessToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value((Object) null))
                .andExpect(jsonPath("$.data.business.businessName").value((Object) null))
                .andExpect(jsonPath("$.data.business.businessRegistrationNumber").value((Object) null))
                .andExpect(jsonPath("$.data.business.mailOrderSalesNumber").value((Object) null))
                .andExpect(jsonPath("$.data.business.ecommerceBusinessCode").value((Object) null));
    }

    @Test
    void 이름을_바꾸면_앞뒤_공백을_떼고_저장하고_내_정보에_나온다() throws Exception {
        updateProfile(accessToken, "  " + NAME + " ")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value(NAME));

        authorized(get(ME_PATH), accessToken).andExpect(jsonPath("$.data.name").value(NAME));
    }

    @Test
    void 이름을_비워서_보내면_지워진다() throws Exception {
        updateProfile(accessToken, NAME).andExpect(status().isOk());

        updateProfile(accessToken, " ")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value((Object) null));
    }

    @Test
    void 이름이_너무_길면_400을_받는다() throws Exception {
        updateProfile(accessToken, "가".repeat(NAME_MAX_LENGTH + 1))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(GlobalErrorCode.INVALID_REQUEST.name()));
        updateProfile(accessToken, "가".repeat(NAME_MAX_LENGTH)).andExpect(status().isOk());
    }

    @Test
    void 사업자_정보를_바꾸면_사업자등록번호의_하이픈을_떼고_저장한다() throws Exception {
        updateBusiness(accessToken, fullBusiness("000-00-00000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.business.businessName").value(BUSINESS_NAME))
                .andExpect(jsonPath("$.data.business.businessRegistrationNumber").value(BUSINESS_REGISTRATION_NUMBER))
                .andExpect(jsonPath("$.data.business.mailOrderSalesNumber").value(MAIL_ORDER_SALES_NUMBER))
                .andExpect(jsonPath("$.data.business.ecommerceBusinessCode").value(ECOMMERCE_BUSINESS_CODE));

        authorized(get(ME_PATH), accessToken)
                .andExpect(jsonPath("$.data.business.businessRegistrationNumber").value(BUSINESS_REGISTRATION_NUMBER));
    }

    @Test
    void 사업자_정보에서_뺀_항목은_지워지고_이름은_그대로다() throws Exception {
        updateProfile(accessToken, NAME).andExpect(status().isOk());
        updateBusiness(accessToken, fullBusiness(BUSINESS_REGISTRATION_NUMBER)).andExpect(status().isOk());

        updateBusiness(accessToken, Map.of("businessName", BUSINESS_NAME, "ecommerceBusinessCode", " "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value(NAME))
                .andExpect(jsonPath("$.data.business.businessName").value(BUSINESS_NAME))
                .andExpect(jsonPath("$.data.business.businessRegistrationNumber").value((Object) null))
                .andExpect(jsonPath("$.data.business.mailOrderSalesNumber").value((Object) null))
                .andExpect(jsonPath("$.data.business.ecommerceBusinessCode").value((Object) null));
    }

    @ParameterizedTest
    @ValueSource(strings = {"000000000", "00000000000", "000-00-0000a", "0000-0-00000", "000 00 00000"})
    void 사업자등록번호가_숫자_10자리가_아니면_400을_받는다(String businessRegistrationNumber) throws Exception {
        updateBusiness(accessToken, Map.of("businessRegistrationNumber", businessRegistrationNumber))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(GlobalErrorCode.INVALID_REQUEST.name()));
    }

    @Test
    void 이름과_사업자등록번호와_통신판매업_신고번호는_암호문으로_저장된다() throws Exception {
        updateProfile(accessToken, NAME).andExpect(status().isOk());
        updateBusiness(accessToken, fullBusiness(BUSINESS_REGISTRATION_NUMBER)).andExpect(status().isOk());
        entityManager.flush();

        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT name, business_registration_number, mail_order_sales_number FROM sellers WHERE id = ?",
                sellerId
        );

        assertThat(row.get("name").toString()).startsWith(ENCRYPTED_PREFIX).doesNotContain(NAME);
        assertThat(row.get("business_registration_number").toString())
                .startsWith(ENCRYPTED_PREFIX)
                .doesNotContain(BUSINESS_REGISTRATION_NUMBER);
        assertThat(row.get("mail_order_sales_number").toString())
                .startsWith(ENCRYPTED_PREFIX)
                .doesNotContain(MAIL_ORDER_SALES_NUMBER);
    }

    @Test
    void 다른_셀러의_프로필과_사업자_정보는_바뀌지_않는다() throws Exception {
        String otherAccessToken = SellerTestSupport.signUpAndLogin(mockMvc, objectMapper, "other@example.com");

        updateProfile(accessToken, NAME).andExpect(status().isOk());
        updateBusiness(accessToken, fullBusiness(BUSINESS_REGISTRATION_NUMBER)).andExpect(status().isOk());

        authorized(get(ME_PATH), otherAccessToken)
                .andExpect(jsonPath("$.data.name").value((Object) null))
                .andExpect(jsonPath("$.data.business.businessName").value((Object) null));
    }

    @Test
    void 토큰_없이는_프로필과_사업자_정보를_바꿀_수_없다() throws Exception {
        mockMvc.perform(patch(PROFILE_PATH).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(put(BUSINESS_PATH).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }

    private ResultActions updateProfile(String token, String name) throws Exception {
        return authorized(
                patch(PROFILE_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("name", name))),
                token
        );
    }

    private ResultActions updateBusiness(String token, Map<String, String> business) throws Exception {
        return authorized(
                put(BUSINESS_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(business)),
                token
        );
    }

    private Map<String, String> fullBusiness(String businessRegistrationNumber) {
        Map<String, String> business = new HashMap<>();
        business.put("businessName", BUSINESS_NAME);
        business.put("businessRegistrationNumber", businessRegistrationNumber);
        business.put("mailOrderSalesNumber", MAIL_ORDER_SALES_NUMBER);
        business.put("ecommerceBusinessCode", ECOMMERCE_BUSINESS_CODE);
        return business;
    }

    private ResultActions authorized(MockHttpServletRequestBuilder request, String token) throws Exception {
        return mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION, SellerTestSupport.BEARER_PREFIX + token));
    }
}
