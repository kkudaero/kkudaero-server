package com.kkudaero.server.domain.seller.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.Map;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kkudaero.server.domain.seller.error.SellerErrorCode;
import com.kkudaero.server.domain.seller.service.LoginAttemptProperties;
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
class SellerLoginAttemptApiTest {

    private static final String LOGIN_PATH = "/api/v1/sellers/login";
    private static final String WITHDRAWAL_PATH = "/api/v1/sellers/me/withdrawal";
    private static final String EMAIL = "seller@example.com";
    private static final String UNKNOWN_EMAIL = "unknown@example.com";
    private static final String WRONG_PASSWORD = "wrong-password";
    private static final String COUNT_ATTEMPTS = "SELECT COUNT(*) FROM login_attempts";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private LoginAttemptProperties properties;

    private String accessToken;

    @BeforeEach
    void setUp() throws Exception {
        accessToken = SellerTestSupport.signUpAndLogin(mockMvc, objectMapper, EMAIL);
    }

    @Test
    void 기준만큼_실패하면_맞는_비밀번호로도_429를_받는다() throws Exception {
        failLogin(EMAIL, properties.maxFailures());

        login(EMAIL, SellerTestSupport.PASSWORD)
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value(SellerErrorCode.SELLER_LOGIN_LOCKED.name()));
    }

    @Test
    void 기준보다_적게_실패한_뒤_성공하면_기록이_지워져_다시_처음부터_센다() throws Exception {
        failLogin(EMAIL, properties.maxFailures() - 1);
        login(EMAIL, SellerTestSupport.PASSWORD).andExpect(status().isOk());
        assertThat(jdbcTemplate.queryForObject(COUNT_ATTEMPTS, Integer.class)).isZero();

        failLogin(EMAIL, properties.maxFailures() - 1);

        login(EMAIL, SellerTestSupport.PASSWORD).andExpect(status().isOk());
    }

    @Test
    void 잠금_시간이_지나면_다시_로그인할_수_있다() throws Exception {
        failLogin(EMAIL, properties.maxFailures());
        entityManager.flush();
        jdbcTemplate.update("UPDATE login_attempts SET locked_until = ?", Instant.now().minusSeconds(1));
        entityManager.clear();

        login(EMAIL, SellerTestSupport.PASSWORD).andExpect(status().isOk());
    }

    @Test
    void 가입하지_않은_이메일도_똑같이_잠기고_다른_이메일에는_영향이_없다() throws Exception {
        failLogin(UNKNOWN_EMAIL, properties.maxFailures());

        login(UNKNOWN_EMAIL, WRONG_PASSWORD)
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value(SellerErrorCode.SELLER_LOGIN_LOCKED.name()));
        login(EMAIL, SellerTestSupport.PASSWORD).andExpect(status().isOk());
    }

    @Test
    void 대소문자와_공백이_달라도_같은_이메일로_센다() throws Exception {
        failLogin(" Seller@Example.com ", properties.maxFailures());

        login(EMAIL, SellerTestSupport.PASSWORD).andExpect(status().isTooManyRequests());
    }

    @Test
    void 실패_기록에는_이메일_원문을_저장하지_않는다() throws Exception {
        failLogin(EMAIL, 1);
        entityManager.flush();

        String emailHash = jdbcTemplate.queryForObject("SELECT email_hash FROM login_attempts", String.class);

        assertThat(emailHash).doesNotContain("@").hasSize(64);
    }

    @Test
    void 탈퇴하면_실패_기록도_지워진다() throws Exception {
        failLogin(EMAIL, 1);

        mockMvc.perform(post(WITHDRAWAL_PATH)
                        .header(HttpHeaders.AUTHORIZATION, SellerTestSupport.BEARER_PREFIX + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("password", SellerTestSupport.PASSWORD))))
                .andExpect(status().isOk());

        assertThat(jdbcTemplate.queryForObject(COUNT_ATTEMPTS, Integer.class)).isZero();
    }

    private void failLogin(String email, int times) throws Exception {
        for (int count = 0; count < times; count++) {
            login(email, WRONG_PASSWORD)
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value(SellerErrorCode.SELLER_LOGIN_FAILED.name()));
        }
    }

    private ResultActions login(String email, String password) throws Exception {
        return mockMvc.perform(post(LOGIN_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("email", email, "password", password))));
    }
}
