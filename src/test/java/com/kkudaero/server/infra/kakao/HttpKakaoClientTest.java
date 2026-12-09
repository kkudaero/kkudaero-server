package com.kkudaero.server.infra.kakao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.time.Duration;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.response.DefaultResponseCreator;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

class HttpKakaoClientTest {

    private static final String TOKEN_URL = "https://kauth.test/oauth/token";
    private static final String USER_URL = "https://kapi.test/v2/user/me";
    private static final String UNLINK_URL = "https://kapi.test/v1/user/unlink";
    private static final String REST_API_KEY = "test-rest-api-key";
    private static final String CLIENT_SECRET = "test-client-secret";
    private static final String ADMIN_KEY = "test-admin-key";
    private static final String CODE = "test-authorization-code";
    private static final String REDIRECT_URI = "http://localhost:3000/login/kakao";
    private static final String ACCESS_TOKEN = "test-kakao-access-token";
    private static final long KAKAO_ID = 1000000001L;
    private static final String EMAIL = "kakao@example.com";
    private static final Duration TIMEOUT = Duration.ofSeconds(1);
    private static final String TOKEN_BODY = """
            {"token_type": "bearer", "access_token": "test-kakao-access-token", "expires_in": 21599,
             "refresh_token": "test-kakao-refresh-token", "refresh_token_expires_in": 5183999}
            """;
    private static final String USER_BODY_FORMAT = """
            {"id": 1000000001, "connected_at": "2026-12-01T00:00:00Z",
             "kakao_account": {"email_needs_agreement": false, "is_email_valid": %s, "is_email_verified": %s,
                               "email": "kakao@example.com"}}
            """;
    private static final String USER_BODY_WITHOUT_ACCOUNT = "{\"id\": 1000000001}";
    private static final String ERROR_BODY_FORMAT = """
            {"error": "%s", "error_description": "test description", "error_code": "%s"}
            """;

    private RestClient.Builder builder;
    private MockRestServiceServer server;
    private HttpKakaoClient client;

    @BeforeEach
    void setUp() {
        builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = client(REST_API_KEY, CLIENT_SECRET, ADMIN_KEY);
    }

    @Test
    void 인가_코드로_토큰을_받아_사용자_정보를_조회한다() {
        server.expect(once(), requestTo(TOKEN_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().formDataContains(Map.of(
                        "grant_type", "authorization_code",
                        "client_id", REST_API_KEY,
                        "client_secret", CLIENT_SECRET,
                        "redirect_uri", REDIRECT_URI,
                        "code", CODE
                )))
                .andRespond(json(TOKEN_BODY));
        server.expect(once(), requestTo(USER_URL))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer " + ACCESS_TOKEN))
                .andRespond(json(USER_BODY_FORMAT.formatted(true, true)));

        KakaoUser user = client.getUser(CODE, REDIRECT_URI);

        assertThat(user).isEqualTo(new KakaoUser(KAKAO_ID, EMAIL));
        server.verify();
    }

    @Test
    void 클라이언트_시크릿이_없으면_보내지_않는다() {
        client = client(REST_API_KEY, "", ADMIN_KEY);
        server.expect(once(), requestTo(TOKEN_URL))
                .andExpect(content().formData(form(Map.of(
                        "grant_type", "authorization_code",
                        "client_id", REST_API_KEY,
                        "redirect_uri", REDIRECT_URI,
                        "code", CODE
                ))))
                .andRespond(json(TOKEN_BODY));
        server.expect(once(), requestTo(USER_URL)).andRespond(json(USER_BODY_WITHOUT_ACCOUNT));

        assertThat(client.getUser(CODE, REDIRECT_URI).findVerifiedEmail()).isEmpty();
        server.verify();
    }

    @Test
    void 확인되지_않았거나_유효하지_않은_이메일은_받지_않는다() {
        server.expect(once(), requestTo(TOKEN_URL)).andRespond(json(TOKEN_BODY));
        server.expect(once(), requestTo(USER_URL)).andRespond(json(USER_BODY_FORMAT.formatted(true, false)));
        server.expect(once(), requestTo(TOKEN_URL)).andRespond(json(TOKEN_BODY));
        server.expect(once(), requestTo(USER_URL)).andRespond(json(USER_BODY_FORMAT.formatted(false, true)));

        assertThat(client.getUser(CODE, REDIRECT_URI)).isEqualTo(new KakaoUser(KAKAO_ID, null));
        assertThat(client.getUser(CODE, REDIRECT_URI)).isEqualTo(new KakaoUser(KAKAO_ID, null));
        server.verify();
    }

    @Test
    void 인가_코드가_틀렸으면_인증_실패_예외를_던진다() {
        server.expect(once(), requestTo(TOKEN_URL))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(ERROR_BODY_FORMAT.formatted("invalid_grant", "KOE320")));

        assertThatThrownBy(() -> client.getUser(CODE, REDIRECT_URI))
                .isInstanceOf(KakaoAuthenticationException.class);
        server.verify();
    }

    @Test
    void 앱_설정이_틀려_거절되면_일시_장애_예외를_던진다() {
        server.expect(once(), requestTo(TOKEN_URL))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(ERROR_BODY_FORMAT.formatted("invalid_client", "KOE010")));

        assertThatThrownBy(() -> client.getUser(CODE, REDIRECT_URI))
                .isInstanceOf(KakaoUnavailableException.class);
    }

    @Test
    void 오류_응답을_읽을_수_없으면_일시_장애_예외를_던진다() {
        server.expect(once(), requestTo(TOKEN_URL))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST).contentType(MediaType.TEXT_PLAIN).body("bad request"));

        assertThatThrownBy(() -> client.getUser(CODE, REDIRECT_URI))
                .isInstanceOf(KakaoUnavailableException.class);
    }

    @Test
    void 카카오_서버가_실패하면_일시_장애_예외를_던진다() {
        server.expect(once(), requestTo(TOKEN_URL)).andRespond(withServerError());
        server.expect(once(), requestTo(TOKEN_URL)).andRespond(json(TOKEN_BODY));
        server.expect(once(), requestTo(USER_URL)).andRespond(withServerError());

        assertThatThrownBy(() -> client.getUser(CODE, REDIRECT_URI))
                .isInstanceOf(KakaoUnavailableException.class);
        assertThatThrownBy(() -> client.getUser(CODE, REDIRECT_URI))
                .isInstanceOf(KakaoUnavailableException.class);
        server.verify();
    }

    @Test
    void 토큰이나_회원번호가_없는_응답이면_일시_장애_예외를_던진다() {
        server.expect(once(), requestTo(TOKEN_URL)).andRespond(json("{}"));
        server.expect(once(), requestTo(TOKEN_URL)).andRespond(json(TOKEN_BODY));
        server.expect(once(), requestTo(USER_URL)).andRespond(json("{}"));

        assertThatThrownBy(() -> client.getUser(CODE, REDIRECT_URI))
                .isInstanceOf(KakaoUnavailableException.class);
        assertThatThrownBy(() -> client.getUser(CODE, REDIRECT_URI))
                .isInstanceOf(KakaoUnavailableException.class);
        server.verify();
    }

    @Test
    void REST_API_키가_없으면_카카오를_부르지_않고_일시_장애_예외를_던진다() {
        client = client(" ", CLIENT_SECRET, ADMIN_KEY);

        assertThatThrownBy(() -> client.getUser(CODE, REDIRECT_URI))
                .isInstanceOf(KakaoUnavailableException.class);
        server.verify();
    }

    @Test
    void 어드민_키와_회원번호로_연결을_끊는다() {
        server.expect(once(), requestTo(UNLINK_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "KakaoAK " + ADMIN_KEY))
                .andExpect(content().formData(form(Map.of(
                        "target_id_type", "user_id",
                        "target_id", String.valueOf(KAKAO_ID)
                ))))
                .andRespond(json("{\"id\": 1000000001}"));

        client.unlink(KAKAO_ID);

        server.verify();
    }

    @Test
    void 연결_끊기가_실패하거나_어드민_키가_없으면_일시_장애_예외를_던진다() {
        server.expect(once(), requestTo(UNLINK_URL)).andRespond(withStatus(HttpStatus.BAD_REQUEST));

        assertThatThrownBy(() -> client.unlink(KAKAO_ID)).isInstanceOf(KakaoUnavailableException.class);
        server.verify();

        client = client(REST_API_KEY, CLIENT_SECRET, "");
        assertThatThrownBy(() -> client.unlink(KAKAO_ID)).isInstanceOf(KakaoUnavailableException.class);
        server.verify();
    }

    private DefaultResponseCreator json(String body) {
        return withSuccess(body, MediaType.APPLICATION_JSON);
    }

    private MultiValueMap<String, String> form(Map<String, String> values) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        values.forEach(form::add);
        return form;
    }

    private HttpKakaoClient client(String restApiKey, String clientSecret, String adminKey) {
        return new HttpKakaoClient(
                builder.build(),
                new KakaoProperties(
                        TOKEN_URL, USER_URL, UNLINK_URL, restApiKey, clientSecret, adminKey, TIMEOUT, TIMEOUT
                )
        );
    }
}
