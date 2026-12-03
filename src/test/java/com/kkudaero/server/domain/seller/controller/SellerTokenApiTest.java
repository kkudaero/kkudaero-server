package com.kkudaero.server.domain.seller.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.Map;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kkudaero.server.domain.seller.error.SellerErrorCode;
import com.kkudaero.server.global.error.GlobalErrorCode;
import com.kkudaero.server.global.security.JwtProperties;
import com.kkudaero.server.global.security.RefreshTokenGenerator;
import com.kkudaero.server.support.SellerTestSupport;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class SellerTokenApiTest {

    private static final String SELLERS_PATH = "/api/v1/sellers";
    private static final String LOGIN_PATH = "/api/v1/sellers/login";
    private static final String TOKEN_PATH = "/api/v1/sellers/token";
    private static final String LOGOUT_PATH = "/api/v1/sellers/logout";
    private static final String ME_PATH = "/api/v1/sellers/me";
    private static final String WITHDRAWAL_PATH = "/api/v1/sellers/me/withdrawal";
    private static final String EMAIL = "seller@example.com";
    private static final String REFRESH_TOKEN_KEY = "refreshToken";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private RefreshTokenGenerator refreshTokenGenerator;

    @Autowired
    private JwtProperties jwtProperties;

    @Autowired
    private EntityManager entityManager;

    @BeforeEach
    void setUp() throws Exception {
        postJson(SELLERS_PATH, credentials()).andExpect(status().isCreated());
    }

    @Test
    void 로그인하면_리프레시_토큰을_받고_DB에는_해시만_저장된다() throws Exception {
        JsonNode tokens = login();
        String refreshToken = tokens.get(REFRESH_TOKEN_KEY).asText();

        String storedHash = jdbcTemplate.queryForObject("SELECT token_hash FROM refresh_tokens", String.class);

        assertThat(refreshToken).isNotBlank();
        assertThat(storedHash).isEqualTo(refreshTokenGenerator.hash(refreshToken)).isNotEqualTo(refreshToken);
        assertThat(Instant.parse(tokens.get("refreshTokenExpiresAt").asText()))
                .isAfter(Instant.parse(tokens.get("expiresAt").asText()));
    }

    @Test
    void 리프레시_토큰으로_새_토큰을_받으면_새_액세스_토큰으로_조회된다() throws Exception {
        String refreshToken = login().get(REFRESH_TOKEN_KEY).asText();

        JsonNode reissued = data(refresh(refreshToken).andExpect(status().isOk()));

        assertThat(reissued.get(REFRESH_TOKEN_KEY).asText()).isNotBlank().isNotEqualTo(refreshToken);
        mockMvc.perform(get(ME_PATH).header(
                        HttpHeaders.AUTHORIZATION,
                        SellerTestSupport.BEARER_PREFIX + reissued.get("accessToken").asText()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email").value(EMAIL));
    }

    @Test
    void 쓴_지_오래된_리프레시_토큰을_다시_보내면_새로_받은_토큰까지_무효가_된다() throws Exception {
        String refreshToken = login().get(REFRESH_TOKEN_KEY).asText();
        String rotated = data(refresh(refreshToken)).get(REFRESH_TOKEN_KEY).asText();
        passReuseGrace();

        refresh(refreshToken)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(SellerErrorCode.SELLER_REFRESH_TOKEN_INVALID.name()));

        refresh(rotated).andExpect(status().isUnauthorized());
    }

    @Test
    void 방금_쓴_리프레시_토큰을_다시_보내면_새_토큰을_받고_먼저_받은_토큰도_쓸_수_있다() throws Exception {
        String refreshToken = login().get(REFRESH_TOKEN_KEY).asText();
        String first = data(refresh(refreshToken)).get(REFRESH_TOKEN_KEY).asText();

        String second = data(refresh(refreshToken).andExpect(status().isOk())).get(REFRESH_TOKEN_KEY).asText();

        assertThat(second).isNotBlank().isNotEqualTo(first).isNotEqualTo(refreshToken);
        refresh(first).andExpect(status().isOk());
        refresh(second).andExpect(status().isOk());
    }

    @Test
    void 다른_셀러의_토큰_재사용은_내_토큰에_영향을_주지_않는다() throws Exception {
        String myRefreshToken = login().get(REFRESH_TOKEN_KEY).asText();
        Map<String, String> other = Map.of("email", "other@example.com", "password", SellerTestSupport.PASSWORD);
        postJson(SELLERS_PATH, other).andExpect(status().isCreated());
        String otherRefreshToken = data(postJson(LOGIN_PATH, other)).get(REFRESH_TOKEN_KEY).asText();
        refresh(otherRefreshToken).andExpect(status().isOk());
        passReuseGrace();

        refresh(otherRefreshToken).andExpect(status().isUnauthorized());

        refresh(myRefreshToken).andExpect(status().isOk());
    }

    @Test
    void 만료된_리프레시_토큰은_401을_받는다() throws Exception {
        String refreshToken = login().get(REFRESH_TOKEN_KEY).asText();
        jdbcTemplate.update("UPDATE refresh_tokens SET expires_at = ?", Instant.now().minusSeconds(1));
        entityManager.clear();

        refresh(refreshToken)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(SellerErrorCode.SELLER_REFRESH_TOKEN_INVALID.name()));
    }

    @Test
    void 없는_토큰은_401을_빈_토큰은_400을_받는다() throws Exception {
        refresh("unknown-token")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(SellerErrorCode.SELLER_REFRESH_TOKEN_INVALID.name()));
        refresh(" ")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(GlobalErrorCode.INVALID_REQUEST.name()));
    }

    @Test
    void 로그아웃하면_그_리프레시_토큰만_못_쓰고_다시_로그아웃해도_성공한다() throws Exception {
        String refreshToken = login().get(REFRESH_TOKEN_KEY).asText();
        String otherDeviceRefreshToken = login().get(REFRESH_TOKEN_KEY).asText();

        logout(refreshToken).andExpect(status().isOk());
        logout(refreshToken).andExpect(status().isOk());

        refresh(refreshToken).andExpect(status().isUnauthorized());
        refresh(otherDeviceRefreshToken).andExpect(status().isOk());
    }

    @Test
    void 탈퇴하면_리프레시_토큰도_지워진다() throws Exception {
        JsonNode tokens = login();

        mockMvc.perform(post(WITHDRAWAL_PATH)
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                SellerTestSupport.BEARER_PREFIX + tokens.get("accessToken").asText())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("password", SellerTestSupport.PASSWORD))))
                .andExpect(status().isOk());

        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM refresh_tokens", Integer.class)).isZero();
        refresh(tokens.get(REFRESH_TOKEN_KEY).asText()).andExpect(status().isUnauthorized());
    }

    private void passReuseGrace() {
        Instant usedAt = Instant.now().minus(jwtProperties.refreshTokenReuseGrace()).minusSeconds(1);
        jdbcTemplate.update("UPDATE refresh_tokens SET used_at = ? WHERE used_at IS NOT NULL", usedAt);
        entityManager.clear();
    }

    private JsonNode login() throws Exception {
        return data(postJson(LOGIN_PATH, credentials()).andExpect(status().isOk()));
    }

    private ResultActions refresh(String refreshToken) throws Exception {
        return postJson(TOKEN_PATH, Map.of(REFRESH_TOKEN_KEY, refreshToken));
    }

    private ResultActions logout(String refreshToken) throws Exception {
        return postJson(LOGOUT_PATH, Map.of(REFRESH_TOKEN_KEY, refreshToken));
    }

    private ResultActions postJson(String path, Map<String, String> body) throws Exception {
        return mockMvc.perform(post(path)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)));
    }

    private JsonNode data(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString()).get("data");
    }

    private static Map<String, String> credentials() {
        return Map.of("email", EMAIL, "password", SellerTestSupport.PASSWORD);
    }
}
