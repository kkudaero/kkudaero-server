package com.kkudaero.server.domain.seller.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kkudaero.server.domain.seller.error.SellerErrorCode;
import com.kkudaero.server.global.error.GlobalErrorCode;
import com.kkudaero.server.infra.kakao.KakaoAuthenticationException;
import com.kkudaero.server.infra.kakao.KakaoClient;
import com.kkudaero.server.infra.kakao.KakaoUnavailableException;
import com.kkudaero.server.infra.kakao.KakaoUser;
import com.kkudaero.server.support.SellerTestSupport;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class SellerKakaoApiTest {

    private static final String KAKAO_LOGIN_PATH = "/api/v1/sellers/login/kakao";
    private static final String LOGIN_PATH = "/api/v1/sellers/login";
    private static final String TOKEN_PATH = "/api/v1/sellers/token";
    private static final String ME_PATH = "/api/v1/sellers/me";
    private static final String PASSWORD_PATH = "/api/v1/sellers/me/password";
    private static final String WITHDRAWAL_PATH = "/api/v1/sellers/me/withdrawal";
    private static final String CODE = "test-authorization-code";
    private static final String REDIRECT_URI = "http://localhost:3000/login/kakao";
    private static final long KAKAO_ID = 1000000001L;
    private static final long OTHER_KAKAO_ID = 1000000002L;
    private static final String EMAIL = "kakao@example.com";
    private static final String NEW_PASSWORD = "new-password-5678";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private EntityManager entityManager;

    @MockitoBean
    private KakaoClient kakaoClient;

    @Test
    void 처음_카카오로_로그인하면_가입되고_토큰을_받는다() throws Exception {
        givenKakaoUser(KAKAO_ID, " Kakao@Example.com ");

        JsonNode tokens = readBody(loginWithKakao().andExpect(status().isOk()));

        authorized(get(ME_PATH), accessToken(tokens))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email").value(EMAIL))
                .andExpect(jsonPath("$.data.loginProvider").value("KAKAO"))
                .andExpect(jsonPath("$.data.name").value((Object) null));
        postJson(TOKEN_PATH, Map.of("refreshToken", tokens.at("/data/refreshToken").asText()))
                .andExpect(status().isOk());
    }

    @Test
    void 다시_카카오로_로그인하면_같은_셀러로_들어온다() throws Exception {
        givenKakaoUser(KAKAO_ID, EMAIL);
        long firstSellerId = sellerId(readBody(loginWithKakao().andExpect(status().isOk())));

        givenKakaoUser(KAKAO_ID, "changed@example.com");
        JsonNode tokens = readBody(loginWithKakao().andExpect(status().isOk()));

        assertThat(sellerId(tokens)).isEqualTo(firstSellerId);
        authorized(get(ME_PATH), accessToken(tokens)).andExpect(jsonPath("$.data.email").value(EMAIL));
    }

    @Test
    void 카카오가_이메일을_주지_않아도_가입되고_이메일은_null이다() throws Exception {
        givenKakaoUser(KAKAO_ID, null);
        JsonNode first = readBody(loginWithKakao().andExpect(status().isOk()));
        givenKakaoUser(OTHER_KAKAO_ID, null);
        JsonNode second = readBody(loginWithKakao().andExpect(status().isOk()));

        assertThat(sellerId(second)).isNotEqualTo(sellerId(first));
        authorized(get(ME_PATH), accessToken(first))
                .andExpect(jsonPath("$.data.email").value((Object) null))
                .andExpect(jsonPath("$.data.loginProvider").value("KAKAO"));
    }

    @Test
    void 카카오_이메일로_이미_가입한_계정이_있으면_409를_받고_합쳐지지_않는다() throws Exception {
        String emailAccessToken = SellerTestSupport.signUpAndLogin(mockMvc, objectMapper, EMAIL);
        givenKakaoUser(KAKAO_ID, EMAIL);

        loginWithKakao()
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(SellerErrorCode.SELLER_EMAIL_DUPLICATED.name()));

        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sellers WHERE kakao_id IS NOT NULL", Integer.class)).isZero();
        authorized(get(ME_PATH), emailAccessToken).andExpect(jsonPath("$.data.loginProvider").value("EMAIL"));
    }

    @Test
    void 인가_코드가_틀렸으면_401을_받는다() throws Exception {
        when(kakaoClient.getUser(CODE, REDIRECT_URI)).thenThrow(new KakaoAuthenticationException("인증 실패"));

        loginWithKakao()
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(SellerErrorCode.SELLER_KAKAO_LOGIN_FAILED.name()));
    }

    @Test
    void 카카오와_통신하지_못하면_503을_받는다() throws Exception {
        when(kakaoClient.getUser(CODE, REDIRECT_URI)).thenThrow(new KakaoUnavailableException("일시 장애"));

        loginWithKakao()
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value(SellerErrorCode.SELLER_KAKAO_LOGIN_UNAVAILABLE.name()));
    }

    @Test
    void 인가_코드나_Redirect_URI가_비어_있으면_400을_받는다() throws Exception {
        postJson(KAKAO_LOGIN_PATH, Map.of("code", " ", "redirectUri", REDIRECT_URI))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(GlobalErrorCode.INVALID_REQUEST.name()));
        postJson(KAKAO_LOGIN_PATH, Map.of("code", CODE))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(GlobalErrorCode.INVALID_REQUEST.name()));
    }

    @Test
    void 카카오로_가입한_이메일로는_비밀번호_로그인을_할_수_없다() throws Exception {
        givenKakaoUser(KAKAO_ID, EMAIL);
        loginWithKakao().andExpect(status().isOk());

        postJson(LOGIN_PATH, Map.of("email", EMAIL, "password", SellerTestSupport.PASSWORD))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(SellerErrorCode.SELLER_LOGIN_FAILED.name()));
    }

    @Test
    void 카카오로_가입한_계정은_비밀번호를_바꿀_수_없다() throws Exception {
        givenKakaoUser(KAKAO_ID, EMAIL);
        String accessToken = accessToken(readBody(loginWithKakao().andExpect(status().isOk())));

        authorized(
                patch(PASSWORD_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "currentPassword", SellerTestSupport.PASSWORD, "newPassword", NEW_PASSWORD))),
                accessToken
        )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(SellerErrorCode.SELLER_PASSWORD_NOT_SET.name()));
    }

    @Test
    void 카카오로_가입한_계정은_비밀번호_없이_탈퇴한다() throws Exception {
        givenKakaoUser(KAKAO_ID, null);
        JsonNode tokens = readBody(loginWithKakao().andExpect(status().isOk()));
        long sellerId = sellerId(tokens);

        authorized(post(WITHDRAWAL_PATH).contentType(MediaType.APPLICATION_JSON).content("{}"), accessToken(tokens))
                .andExpect(status().isOk());
        entityManager.flush();

        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sellers WHERE id = ?", Integer.class, sellerId)).isZero();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM refresh_tokens WHERE seller_id = ?", Integer.class, sellerId)).isZero();
    }

    private void givenKakaoUser(long kakaoId, String email) {
        when(kakaoClient.getUser(CODE, REDIRECT_URI)).thenReturn(new KakaoUser(kakaoId, email));
    }

    private ResultActions loginWithKakao() throws Exception {
        return postJson(KAKAO_LOGIN_PATH, Map.of("code", CODE, "redirectUri", REDIRECT_URI));
    }

    private ResultActions postJson(String path, Map<String, String> body) throws Exception {
        return mockMvc.perform(post(path)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)));
    }

    private JsonNode readBody(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString());
    }

    private String accessToken(JsonNode tokens) {
        return tokens.at("/data/accessToken").asText();
    }

    private long sellerId(JsonNode tokens) throws Exception {
        return SellerTestSupport.getSellerId(mockMvc, objectMapper, accessToken(tokens));
    }

    private ResultActions authorized(MockHttpServletRequestBuilder request, String token) throws Exception {
        return mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION, SellerTestSupport.BEARER_PREFIX + token));
    }
}
