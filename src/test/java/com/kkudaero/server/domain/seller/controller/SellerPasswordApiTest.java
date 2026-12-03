package com.kkudaero.server.domain.seller.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kkudaero.server.domain.seller.error.SellerErrorCode;
import com.kkudaero.server.global.error.GlobalErrorCode;
import com.kkudaero.server.support.SellerTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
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
class SellerPasswordApiTest {

    private static final String SELLERS_PATH = "/api/v1/sellers";
    private static final String LOGIN_PATH = "/api/v1/sellers/login";
    private static final String TOKEN_PATH = "/api/v1/sellers/token";
    private static final String PASSWORD_PATH = "/api/v1/sellers/me/password";
    private static final String EMAIL = "seller@example.com";
    private static final String OTHER_EMAIL = "other@example.com";
    private static final String NEW_PASSWORD = "new-password-5678";
    private static final String ACCESS_TOKEN_POINTER = "/data/accessToken";
    private static final String REFRESH_TOKEN_POINTER = "/data/refreshToken";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private String accessToken;
    private String refreshToken;

    @BeforeEach
    void setUp() throws Exception {
        signUp(EMAIL);
        JsonNode tokens = readBody(login(EMAIL, SellerTestSupport.PASSWORD).andExpect(status().isOk()));
        accessToken = tokens.at(ACCESS_TOKEN_POINTER).asText();
        refreshToken = tokens.at(REFRESH_TOKEN_POINTER).asText();
    }

    @Test
    void 비밀번호를_바꾸면_새_비밀번호로만_로그인된다() throws Exception {
        changePassword(accessToken, SellerTestSupport.PASSWORD, NEW_PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("SUCCESS"));

        login(EMAIL, SellerTestSupport.PASSWORD)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(SellerErrorCode.SELLER_LOGIN_FAILED.name()));
        login(EMAIL, NEW_PASSWORD).andExpect(status().isOk());
    }

    @Test
    void 비밀번호를_바꾸면_이전_리프레시_토큰은_못_쓰고_응답의_새_토큰은_쓸_수_있다() throws Exception {
        String otherDeviceRefreshToken = readBody(login(EMAIL, SellerTestSupport.PASSWORD))
                .at(REFRESH_TOKEN_POINTER).asText();

        JsonNode changed = readBody(
                changePassword(accessToken, SellerTestSupport.PASSWORD, NEW_PASSWORD).andExpect(status().isOk()));

        refresh(refreshToken)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(SellerErrorCode.SELLER_REFRESH_TOKEN_INVALID.name()));
        refresh(otherDeviceRefreshToken).andExpect(status().isUnauthorized());
        refresh(changed.at(REFRESH_TOKEN_POINTER).asText())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty());
    }

    @Test
    void 다른_셀러의_리프레시_토큰은_그대로_쓸_수_있다() throws Exception {
        signUp(OTHER_EMAIL);
        String otherRefreshToken = readBody(login(OTHER_EMAIL, SellerTestSupport.PASSWORD))
                .at(REFRESH_TOKEN_POINTER).asText();

        changePassword(accessToken, SellerTestSupport.PASSWORD, NEW_PASSWORD).andExpect(status().isOk());

        refresh(otherRefreshToken).andExpect(status().isOk());
        login(OTHER_EMAIL, SellerTestSupport.PASSWORD).andExpect(status().isOk());
    }

    @Test
    void 현재_비밀번호가_틀리면_403을_받고_비밀번호와_토큰이_그대로다() throws Exception {
        changePassword(accessToken, SellerTestSupport.PASSWORD + "!", NEW_PASSWORD)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(SellerErrorCode.SELLER_PASSWORD_MISMATCH.name()));

        login(EMAIL, SellerTestSupport.PASSWORD).andExpect(status().isOk());
        refresh(refreshToken).andExpect(status().isOk());
    }

    @Test
    void 새_비밀번호가_현재와_같으면_400을_받고_토큰이_그대로다() throws Exception {
        changePassword(accessToken, SellerTestSupport.PASSWORD, SellerTestSupport.PASSWORD)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(SellerErrorCode.SELLER_PASSWORD_UNCHANGED.name()));

        refresh(refreshToken).andExpect(status().isOk());
    }

    @ParameterizedTest
    @ValueSource(strings = {"short-1", "has space 1234", "한글비밀번호1234", ""})
    void 새_비밀번호가_규칙에_맞지_않으면_400을_받는다(String newPassword) throws Exception {
        changePassword(accessToken, SellerTestSupport.PASSWORD, newPassword)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(GlobalErrorCode.INVALID_REQUEST.name()));

        login(EMAIL, SellerTestSupport.PASSWORD).andExpect(status().isOk());
    }

    @Test
    void 토큰_없이는_비밀번호를_바꿀_수_없다() throws Exception {
        mockMvc.perform(patch(PASSWORD_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(passwordChange(SellerTestSupport.PASSWORD, NEW_PASSWORD)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(GlobalErrorCode.UNAUTHORIZED.name()));

        login(EMAIL, SellerTestSupport.PASSWORD).andExpect(status().isOk());
    }

    private void signUp(String email) throws Exception {
        mockMvc.perform(post(SELLERS_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(credentials(email, SellerTestSupport.PASSWORD)))
                .andExpect(status().isCreated());
    }

    private ResultActions login(String email, String password) throws Exception {
        return mockMvc.perform(post(LOGIN_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .content(credentials(email, password)));
    }

    private ResultActions refresh(String refreshTokenValue) throws Exception {
        return mockMvc.perform(post(TOKEN_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("refreshToken", refreshTokenValue))));
    }

    private ResultActions changePassword(String token, String currentPassword, String newPassword) throws Exception {
        return mockMvc.perform(patch(PASSWORD_PATH)
                .header(HttpHeaders.AUTHORIZATION, SellerTestSupport.BEARER_PREFIX + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(passwordChange(currentPassword, newPassword)));
    }

    private String passwordChange(String currentPassword, String newPassword) throws Exception {
        return objectMapper.writeValueAsString(
                Map.of("currentPassword", currentPassword, "newPassword", newPassword));
    }

    private String credentials(String email, String password) throws Exception {
        return objectMapper.writeValueAsString(Map.of("email", email, "password", password));
    }

    private JsonNode readBody(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString());
    }
}
