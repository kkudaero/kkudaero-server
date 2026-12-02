package com.kkudaero.server.domain.seller.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kkudaero.server.support.SellerTestSupport;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class SellerCleanupSchedulerTest {

    private static final String INSERT_ATTEMPT = """
            INSERT INTO login_attempts (email_hash, failure_count, locked_until, created_at, updated_at)
            VALUES (?, 1, ?, ?, ?)
            """;
    private static final String INSERT_TOKEN = """
            INSERT INTO refresh_tokens (seller_id, token_hash, expires_at, used_at, created_at, updated_at)
            VALUES (?, ?, ?, ?, ?, ?)
            """;
    private static final Duration MARGIN = Duration.ofMinutes(1);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private SellerCleanupScheduler scheduler;

    @Autowired
    private LoginAttemptProperties properties;

    @Test
    void 만료된_리프레시_토큰만_지우고_이미_쓴_토큰은_만료_전까지_남긴다() throws Exception {
        String accessToken = SellerTestSupport.signUpAndLogin(mockMvc, objectMapper, "seller@example.com");
        long sellerId = SellerTestSupport.getSellerId(mockMvc, objectMapper, accessToken);
        entityManager.flush();
        Instant now = Instant.now();
        insertToken(sellerId, "expired", now.minus(MARGIN), null);
        insertToken(sellerId, "used", now.plus(MARGIN), now.minus(MARGIN));

        scheduler.deleteExpiredRecords();

        List<String> remaining = jdbcTemplate.queryForList("SELECT token_hash FROM refresh_tokens", String.class);
        assertThat(remaining).hasSize(2).contains("used").doesNotContain("expired");
    }

    @Test
    void 보관_기간이_지나고_잠겨_있지_않은_로그인_실패_기록만_지운다() {
        Instant now = Instant.now();
        Instant old = now.minus(properties.retention()).minus(MARGIN);
        insertAttempt("old", null, old);
        insertAttempt("old-lock-ended", old, old);
        insertAttempt("old-still-locked", now.plus(MARGIN), old);
        insertAttempt("recent", null, now.minus(MARGIN));

        scheduler.deleteExpiredRecords();
        scheduler.deleteExpiredRecords();

        List<String> remaining = jdbcTemplate.queryForList("SELECT email_hash FROM login_attempts", String.class);
        assertThat(remaining).containsExactlyInAnyOrder("old-still-locked", "recent");
    }

    @Test
    void 한쪽_정리가_실패해도_다른_쪽은_실행한다() {
        SellerTokenService sellerTokenService = mock(SellerTokenService.class);
        LoginAttemptService loginAttemptService = mock(LoginAttemptService.class);
        given(sellerTokenService.deleteExpiredTokens(any())).willThrow(new IllegalStateException());

        new SellerCleanupScheduler(sellerTokenService, loginAttemptService, Clock.systemUTC()).deleteExpiredRecords();

        verify(loginAttemptService).deleteStaleAttempts(any());
    }

    private void insertToken(long sellerId, String tokenHash, Instant expiresAt, Instant usedAt) {
        Timestamp createdAt = Timestamp.from(Instant.now());
        jdbcTemplate.update(
                INSERT_TOKEN,
                sellerId,
                tokenHash,
                Timestamp.from(expiresAt),
                toTimestamp(usedAt),
                createdAt,
                createdAt
        );
    }

    private void insertAttempt(String emailHash, Instant lockedUntil, Instant updatedAt) {
        Timestamp updated = Timestamp.from(updatedAt);
        jdbcTemplate.update(INSERT_ATTEMPT, emailHash, toTimestamp(lockedUntil), updated, updated);
    }

    private static Timestamp toTimestamp(Instant instant) {
        return instant == null ? null : Timestamp.from(instant);
    }
}
