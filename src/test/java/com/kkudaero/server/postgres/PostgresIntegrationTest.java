package com.kkudaero.server.postgres;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kkudaero.server.domain.customs.service.CustomsStatusScheduler;
import com.kkudaero.server.domain.seller.service.LoginAttemptProperties;
import com.kkudaero.server.domain.seller.service.SellerCleanupScheduler;
import com.kkudaero.server.global.security.JwtProperties;
import com.kkudaero.server.global.util.HashUtil;
import com.kkudaero.server.infra.kakao.KakaoClient;
import com.kkudaero.server.infra.kakao.KakaoUnavailableException;
import com.kkudaero.server.infra.kakao.KakaoUser;
import com.kkudaero.server.infra.unipass.CargoStatus;
import com.kkudaero.server.infra.unipass.UnipassClient;
import com.kkudaero.server.support.NotificationSettingTestSupport;
import com.kkudaero.server.support.SellerTestSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"test", "postgres"})
@EnabledIfEnvironmentVariable(named = "POSTGRES_TEST_URL", matches = ".+")
class PostgresIntegrationTest {

    private static final String MIGRATION_LOCATION = "classpath:db/migration/V*.sql";
    private static final String ORDERS_PATH = "/api/v1/orders";
    private static final String ORDER_PATH = "/api/v1/orders/{orderId}";
    private static final String NOTIFICATIONS_PATH = "/api/v1/notifications";
    private static final String CHECKLIST_STEP_PATH = "/api/v1/checklist-steps/{step}";
    private static final String CHECKLIST_STEP = "BUSINESS_REGISTRATION";
    private static final String SELLERS_PATH = "/api/v1/sellers";
    private static final String ME_PATH = "/api/v1/sellers/me";
    private static final String PROFILE_PATH = "/api/v1/sellers/me/profile";
    private static final String BUSINESS_PATH = "/api/v1/sellers/me/business";
    private static final String BUSINESS_NAME = "꾸대로상점";
    private static final String BUSINESS_REGISTRATION_NUMBER = "0000000000";
    private static final String LOGIN_PATH = "/api/v1/sellers/login";
    private static final String KAKAO_LOGIN_PATH = "/api/v1/sellers/login/kakao";
    private static final Map<String, String> KAKAO_LOGIN_BODY = Map.of(
            "code", "test-authorization-code", "redirectUri", "http://localhost:3000/login/kakao"
    );
    private static final long KAKAO_ID_ORIGIN = 1_000_000_000L;
    private static final long KAKAO_ID_BOUND = 2_000_000_000L;
    private static final String TOKEN_PATH = "/api/v1/sellers/token";
    private static final String WITHDRAWAL_PATH = "/api/v1/sellers/me/withdrawal";
    private static final String RECIPIENT_NAME = "홍길동";
    private static final String PERSONAL_CUSTOMS_CODE = "P123456789012";
    private static final String ENCRYPTED_PREFIX = "v1:";
    private static final String CUSTOMS_STATUS = "반출완료";
    private static final int CONCURRENT_REQUEST_COUNT = 4;
    private static final Instant FETCHED_AT = Instant.parse("2026-11-28T03:00:00Z");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private CustomsStatusScheduler customsStatusScheduler;

    @Autowired
    private LoginAttemptProperties loginAttemptProperties;

    @Autowired
    private SellerCleanupScheduler sellerCleanupScheduler;

    @Autowired
    private JwtProperties jwtProperties;

    @MockitoBean
    private UnipassClient unipassClient;

    @MockitoBean
    private KakaoClient kakaoClient;

    private String email;
    private String accessToken;
    private long sellerId;
    private boolean isWithdrawn;

    @BeforeEach
    void setUp() throws Exception {
        email = "postgres-" + UUID.randomUUID() + "@example.com";
        accessToken = SellerTestSupport.signUpAndLogin(mockMvc, objectMapper, email);
        sellerId = SellerTestSupport.getSellerId(mockMvc, objectMapper, accessToken);
    }

    @AfterEach
    void tearDown() throws Exception {
        if (!isWithdrawn) {
            withdraw();
        }
    }

    @Test
    void 모든_마이그레이션이_PostgreSQL에_적용된다() throws Exception {
        int migrationFileCount = new PathMatchingResourcePatternResolver().getResources(MIGRATION_LOCATION).length;

        Integer appliedCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM flyway_schema_history WHERE success AND version IS NOT NULL", Integer.class);
        String databaseName = jdbcTemplate.queryForObject("SELECT version()", String.class);

        assertThat(databaseName).startsWith("PostgreSQL");
        assertThat(appliedCount).isEqualTo(migrationFileCount);
    }

    @Test
    void 개인정보는_암호문으로_저장되고_조회하면_원래_값으로_돌아온다() throws Exception {
        long orderId = createOrder("5507410484");

        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT recipient_name, personal_customs_code FROM orders WHERE id = ?", orderId);

        assertThat(row.get("recipient_name").toString()).startsWith(ENCRYPTED_PREFIX).doesNotContain(RECIPIENT_NAME);
        assertThat(row.get("personal_customs_code").toString())
                .startsWith(ENCRYPTED_PREFIX)
                .doesNotContain(PERSONAL_CUSTOMS_CODE);
        perform(get(ORDER_PATH, orderId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.recipientName").value(RECIPIENT_NAME))
                .andExpect(jsonPath("$.data.personalCustomsCode").value(PERSONAL_CUSTOMS_CODE))
                .andExpect(jsonPath("$.data.itemPriceJpy").value(21000));
        perform(get(ORDERS_PATH).param("status", "RECEIVED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.orders.length()").value(1));
    }

    @Test
    void 셀러의_이름과_사업자_정보는_암호문으로_저장되고_조회하면_원래_값으로_돌아온다() throws Exception {
        perform(patch(PROFILE_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("name", RECIPIENT_NAME))))
                .andExpect(status().isOk());
        perform(put(BUSINESS_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                        "businessName", BUSINESS_NAME,
                        "businessRegistrationNumber", BUSINESS_REGISTRATION_NUMBER))))
                .andExpect(status().isOk());

        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT name, business_name, business_registration_number FROM sellers WHERE id = ?", sellerId);

        assertThat(row.get("name").toString()).startsWith(ENCRYPTED_PREFIX).doesNotContain(RECIPIENT_NAME);
        assertThat(row.get("business_registration_number").toString())
                .startsWith(ENCRYPTED_PREFIX)
                .doesNotContain(BUSINESS_REGISTRATION_NUMBER);
        assertThat(row.get("business_name")).isEqualTo(BUSINESS_NAME);
        perform(get(ME_PATH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value(RECIPIENT_NAME))
                .andExpect(jsonPath("$.data.business.businessName").value(BUSINESS_NAME))
                .andExpect(jsonPath("$.data.business.businessRegistrationNumber").value(BUSINESS_REGISTRATION_NUMBER))
                .andExpect(jsonPath("$.data.business.ecommerceBusinessCode").value((Object) null));
    }

    @Test
    void 자동_조회가_알림을_만들고_주문을_지우면_알림도_지워진다() throws Exception {
        String trackingNumber = "PG" + UUID.randomUUID();
        long orderId = createOrder(trackingNumber);
        when(unipassClient.getCargoStatus(trackingNumber)).thenReturn(Optional.of(
                new CargoStatus("26POZ06265I00110321", "통관목록심사완료", CUSTOMS_STATUS, FETCHED_AT, List.of(), FETCHED_AT)
        ));

        customsStatusScheduler.pollCustomsStatuses();
        customsStatusScheduler.pollCustomsStatuses();

        perform(get(ORDER_PATH, orderId))
                .andExpect(jsonPath("$.data.customsStatus").value(CUSTOMS_STATUS))
                .andExpect(jsonPath("$.data.customsCheckedAt").value("2026-11-28T03:00:00Z"));
        perform(get(NOTIFICATIONS_PATH))
                .andExpect(jsonPath("$.data.notifications.length()").value(1))
                .andExpect(jsonPath("$.data.unreadCount").value(1));

        perform(post(NOTIFICATIONS_PATH + "/read-all"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.readCount").value(1));
        perform(get(NOTIFICATIONS_PATH)).andExpect(jsonPath("$.data.unreadCount").value(0));

        perform(delete(ORDER_PATH, orderId)).andExpect(status().isOk());

        assertThat(countRows("notifications")).isZero();
    }

    @Test
    void 탈퇴하면_셀러의_모든_행이_지워진다() throws Exception {
        createOrder("5507410484");
        perform(patch(CHECKLIST_STEP_PATH, CHECKLIST_STEP)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("isCompleted", true))))
                .andExpect(status().isOk());

        updateNotificationSetting().andExpect(status().isOk());

        withdraw();

        assertThat(countRows("orders")).isZero();
        assertThat(countRows("notification_settings")).isZero();
        assertThat(countRows("checklist_completions")).isZero();
        assertThat(countRows("refresh_tokens")).isZero();
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM sellers WHERE id = ?", Integer.class, sellerId))
                .isZero();
    }

    @Test
    void 쓴_지_오래된_리프레시_토큰을_다시_보내면_셀러의_토큰이_모두_지워진다() throws Exception {
        String refreshToken = readRefreshToken(postJson(LOGIN_PATH, Map.of(
                "email", email, "password", SellerTestSupport.PASSWORD)));
        String rotated = readRefreshToken(postJson(TOKEN_PATH, Map.of("refreshToken", refreshToken)));
        assertThat(countRows("refresh_tokens")).isEqualTo(3);
        jdbcTemplate.update(
                "UPDATE refresh_tokens SET used_at = ? WHERE seller_id = ? AND used_at IS NOT NULL",
                Timestamp.from(Instant.now().minus(jwtProperties.refreshTokenReuseGrace()).minusSeconds(1)),
                sellerId
        );

        postJson(TOKEN_PATH, Map.of("refreshToken", refreshToken)).andExpect(status().isUnauthorized());

        assertThat(countRows("refresh_tokens")).isZero();
        postJson(TOKEN_PATH, Map.of("refreshToken", rotated)).andExpect(status().isUnauthorized());
    }

    @Test
    void 같은_리프레시_토큰으로_동시에_재발급해도_모두_새_토큰을_받고_로그아웃되지_않는다() throws Exception {
        String refreshToken = readRefreshToken(postJson(LOGIN_PATH, Map.of(
                "email", email, "password", SellerTestSupport.PASSWORD)));

        List<String> reissued = performConcurrently(
                () -> readRefreshToken(postJson(TOKEN_PATH, Map.of("refreshToken", refreshToken))));

        assertThat(reissued).hasSize(CONCURRENT_REQUEST_COUNT).doesNotHaveDuplicates().doesNotContain(refreshToken);
        for (String token : reissued) {
            postJson(TOKEN_PATH, Map.of("refreshToken", token)).andExpect(status().isOk());
        }
    }

    @Test
    void 같은_단계를_동시에_완료하거나_되돌려도_모두_성공하고_완료_기록은_하나다() throws Exception {
        List<String> completed = performConcurrently(() -> readBody(updateChecklistStep(true)));

        assertThat(completed).hasSize(CONCURRENT_REQUEST_COUNT);
        assertThat(completed.stream().map(this::readCompletedAt).distinct()).hasSize(1).doesNotContain("");
        assertThat(countRows("checklist_completions")).isOne();

        List<String> reverted = performConcurrently(() -> readBody(updateChecklistStep(false)));

        assertThat(reverted).hasSize(CONCURRENT_REQUEST_COUNT);
        assertThat(countRows("checklist_completions")).isZero();
    }

    @Test
    void 알림_설정을_처음_동시에_저장해도_모두_성공하고_행은_하나다() throws Exception {
        List<String> saved = performConcurrently(() -> readBody(updateNotificationSetting()));

        assertThat(saved).hasSize(CONCURRENT_REQUEST_COUNT);
        assertThat(countRows("notification_settings")).isOne();
        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT phone_number, quiet_hours_start FROM notification_settings WHERE seller_id = ?",
                sellerId
        );
        assertThat(row.get("phone_number").toString())
                .startsWith(ENCRYPTED_PREFIX)
                .doesNotContain(NotificationSettingTestSupport.PHONE_NUMBER);
        assertThat(row.get("quiet_hours_start")).isEqualTo("23:30");
        perform(get(NotificationSettingTestSupport.PATH))
                .andExpect(jsonPath("$.data.phoneNumber").value(NotificationSettingTestSupport.PHONE_NUMBER))
                .andExpect(jsonPath("$.data.quietHoursStart").value("23:30"))
                .andExpect(jsonPath("$.data.quietHoursEnd").value("07:00"));
    }

    @Test
    void 같은_카카오_계정으로_동시에_처음_로그인해도_모두_성공하고_셀러는_하나다() throws Exception {
        long kakaoId = givenKakaoUser();

        List<String> kakaoAccessTokens = performConcurrently(() -> readKakaoAccessToken(loginWithKakao()));

        assertThat(kakaoAccessTokens).hasSize(CONCURRENT_REQUEST_COUNT);
        assertThat(countKakaoSellers(kakaoId)).isOne();

        withdrawKakaoSeller(kakaoAccessTokens.getFirst());

        assertThat(countKakaoSellers(kakaoId)).isZero();
        verify(kakaoClient).unlink(kakaoId);
    }

    @Test
    void 카카오_연결_끊기가_실패해도_탈퇴는_끝난다() throws Exception {
        long kakaoId = givenKakaoUser();
        doThrow(new KakaoUnavailableException("일시 장애")).when(kakaoClient).unlink(kakaoId);
        String kakaoAccessToken = readKakaoAccessToken(loginWithKakao());

        withdrawKakaoSeller(kakaoAccessToken);

        assertThat(countKakaoSellers(kakaoId)).isZero();
        verify(kakaoClient).unlink(kakaoId);
    }

    @Test
    void 같은_이메일로_동시에_로그인해도_모두_성공한다() throws Exception {
        Map<String, String> credentials = Map.of("email", email, "password", SellerTestSupport.PASSWORD);

        List<String> refreshTokens = performConcurrently(() -> readRefreshToken(postJson(LOGIN_PATH, credentials)));

        assertThat(refreshTokens).hasSize(CONCURRENT_REQUEST_COUNT).doesNotHaveDuplicates();
    }

    @Test
    void 기록이_없는_이메일로_동시에_로그인에_실패해도_모두_401을_받고_실패가_빠짐없이_기록된다() throws Exception {
        Map<String, String> wrong = Map.of("email", email, "password", "wrong-password");
        assertThat(CONCURRENT_REQUEST_COUNT).isLessThan(loginAttemptProperties.maxFailures());

        List<String> statuses = performConcurrently(
                () -> String.valueOf(postJson(LOGIN_PATH, wrong).andReturn().getResponse().getStatus()));

        assertThat(statuses)
                .hasSize(CONCURRENT_REQUEST_COUNT)
                .containsOnly(String.valueOf(HttpStatus.UNAUTHORIZED.value()));
        assertThat(jdbcTemplate.queryForObject(
                "SELECT failure_count FROM login_attempts WHERE email_hash = ?",
                Integer.class,
                HashUtil.sha256Hex(email)
        )).isEqualTo(CONCURRENT_REQUEST_COUNT);
    }

    @Test
    void 같은_이메일로_동시에_가입하면_하나만_성공하고_나머지는_409를_받는다() throws Exception {
        String newEmail = "postgres-" + UUID.randomUUID() + "@example.com";
        Map<String, String> credentials = Map.of("email", newEmail, "password", SellerTestSupport.PASSWORD);

        List<String> statuses;
        try {
            statuses = performConcurrently(() -> String.valueOf(
                    postJson(SELLERS_PATH, credentials).andReturn().getResponse().getStatus()));
        } finally {
            jdbcTemplate.update("DELETE FROM sellers WHERE email = ?", newEmail);
        }

        assertThat(statuses).containsOnlyOnce(String.valueOf(HttpStatus.CREATED.value()));
        assertThat(statuses.stream().filter(String.valueOf(HttpStatus.CONFLICT.value())::equals))
                .hasSize(CONCURRENT_REQUEST_COUNT - 1);
    }

    @Test
    void 로그인_실패는_오류_응답_뒤에도_기록되어_기준을_넘으면_잠긴다() throws Exception {
        Map<String, String> wrong = Map.of("email", email, "password", "wrong-password");
        for (int count = 0; count < loginAttemptProperties.maxFailures(); count++) {
            postJson(LOGIN_PATH, wrong).andExpect(status().isUnauthorized());
        }

        postJson(LOGIN_PATH, Map.of("email", email, "password", SellerTestSupport.PASSWORD))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void 정리_작업은_유효한_토큰과_최근_실패_기록을_남긴다() throws Exception {
        postJson(LOGIN_PATH, Map.of("email", email, "password", "wrong-password")).andExpect(status().isUnauthorized());
        Integer attemptsBefore = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM login_attempts", Integer.class);

        sellerCleanupScheduler.deleteExpiredRecords();

        assertThat(countRows("refresh_tokens")).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM login_attempts", Integer.class))
                .isEqualTo(attemptsBefore);
    }

    private List<String> performConcurrently(Callable<String> request) throws Exception {
        CyclicBarrier barrier = new CyclicBarrier(CONCURRENT_REQUEST_COUNT);
        Callable<String> aligned = () -> {
            barrier.await();
            return request.call();
        };

        List<String> results = new ArrayList<>();
        ExecutorService executor = Executors.newFixedThreadPool(CONCURRENT_REQUEST_COUNT);
        try {
            for (Future<String> future : executor.invokeAll(Collections.nCopies(CONCURRENT_REQUEST_COUNT, aligned))) {
                results.add(future.get());
            }
        } finally {
            executor.shutdownNow();
        }
        return results;
    }

    private long givenKakaoUser() {
        long kakaoId = ThreadLocalRandom.current().nextLong(KAKAO_ID_ORIGIN, KAKAO_ID_BOUND);
        when(kakaoClient.getUser(KAKAO_LOGIN_BODY.get("code"), KAKAO_LOGIN_BODY.get("redirectUri")))
                .thenReturn(new KakaoUser(kakaoId, null));
        return kakaoId;
    }

    private ResultActions loginWithKakao() throws Exception {
        return postJson(KAKAO_LOGIN_PATH, KAKAO_LOGIN_BODY);
    }

    private String readKakaoAccessToken(ResultActions result) throws Exception {
        return objectMapper.readTree(readBody(result)).at("/data/accessToken").asText();
    }

    private void withdrawKakaoSeller(String kakaoAccessToken) throws Exception {
        mockMvc.perform(post(WITHDRAWAL_PATH)
                        .header(HttpHeaders.AUTHORIZATION, SellerTestSupport.BEARER_PREFIX + kakaoAccessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk());
    }

    private int countKakaoSellers(long kakaoId) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM sellers WHERE kakao_id = ?", Integer.class, kakaoId);
    }

    private ResultActions updateNotificationSetting() throws Exception {
        return perform(put(NotificationSettingTestSupport.PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(NotificationSettingTestSupport.fullSetting())));
    }

    private ResultActions updateChecklistStep(boolean isCompleted) throws Exception {
        return perform(patch(CHECKLIST_STEP_PATH, CHECKLIST_STEP)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("isCompleted", isCompleted))));
    }

    private String readBody(ResultActions result) throws Exception {
        return result.andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    private String readCompletedAt(String body) {
        try {
            return objectMapper.readTree(body).at("/data/completedAt").asText();
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private ResultActions postJson(String path, Map<String, String> body) throws Exception {
        return mockMvc.perform(post(path)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)));
    }

    private String readRefreshToken(ResultActions result) throws Exception {
        String response = result.andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).at("/data/refreshToken").asText();
    }

    private long createOrder(String internationalTrackingNumber) throws Exception {
        Map<String, Object> body = Map.of(
                "productName", "빈티지 카메라",
                "purchaseSource", "메루카리",
                "purchaseDate", "2026-11-20",
                "itemPriceJpy", 21000,
                "localShippingFeeJpy", 800,
                "recipientName", RECIPIENT_NAME,
                "personalCustomsCode", PERSONAL_CUSTOMS_CODE,
                "internationalTrackingNumber", internationalTrackingNumber
        );
        String response = perform(post(ORDERS_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return objectMapper.readTree(response).at("/data/id").asLong();
    }

    private void withdraw() throws Exception {
        perform(post(WITHDRAWAL_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("password", SellerTestSupport.PASSWORD))))
                .andExpect(status().isOk());
        isWithdrawn = true;
    }

    private ResultActions perform(MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(
                request.header(HttpHeaders.AUTHORIZATION, SellerTestSupport.BEARER_PREFIX + accessToken)
        );
    }

    private int countRows(String table) {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM " + table + " WHERE seller_id = ?", Integer.class, sellerId);
    }
}
