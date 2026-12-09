package com.kkudaero.server.infra.kakao;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.util.StringUtils;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Slf4j
@Component
@RequiredArgsConstructor
public class HttpKakaoClient implements KakaoClient {

    private static final String BEARER_PREFIX = "Bearer ";
    private static final String ADMIN_KEY_PREFIX = "KakaoAK ";
    private static final String GRANT_TYPE_PARAM = "grant_type";
    private static final String GRANT_TYPE = "authorization_code";
    private static final String CLIENT_ID_PARAM = "client_id";
    private static final String CLIENT_SECRET_PARAM = "client_secret";
    private static final String REDIRECT_URI_PARAM = "redirect_uri";
    private static final String CODE_PARAM = "code";
    private static final String TARGET_ID_TYPE_PARAM = "target_id_type";
    private static final String TARGET_ID_TYPE = "user_id";
    private static final String TARGET_ID_PARAM = "target_id";

    private final RestClient kakaoRestClient;
    private final KakaoProperties properties;

    @Override
    public KakaoUser getUser(String authorizationCode, String redirectUri) {
        if (!StringUtils.hasText(properties.restApiKey())) {
            throw new KakaoUnavailableException("카카오 REST API 키가 설정되지 않았습니다.");
        }
        return fetchUser(fetchAccessToken(authorizationCode, redirectUri));
    }

    @Override
    public void unlink(long kakaoId) {
        if (!StringUtils.hasText(properties.adminKey())) {
            throw new KakaoUnavailableException("카카오 어드민 키가 설정되지 않았습니다.");
        }

        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add(TARGET_ID_TYPE_PARAM, TARGET_ID_TYPE);
        form.add(TARGET_ID_PARAM, String.valueOf(kakaoId));
        try {
            kakaoRestClient.post()
                    .uri(properties.unlinkUrl())
                    .header(HttpHeaders.AUTHORIZATION, ADMIN_KEY_PREFIX + properties.adminKey())
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException exception) {
            throw unavailable("카카오 연결 끊기 요청이 실패했습니다", exception);
        }
    }

    private String fetchAccessToken(String authorizationCode, String redirectUri) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add(GRANT_TYPE_PARAM, GRANT_TYPE);
        form.add(CLIENT_ID_PARAM, properties.restApiKey());
        form.add(REDIRECT_URI_PARAM, redirectUri);
        form.add(CODE_PARAM, authorizationCode);
        if (StringUtils.hasText(properties.clientSecret())) {
            form.add(CLIENT_SECRET_PARAM, properties.clientSecret());
        }

        KakaoTokenPayload payload;
        try {
            payload = kakaoRestClient.post()
                    .uri(properties.tokenUrl())
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(KakaoTokenPayload.class);
        } catch (HttpClientErrorException exception) {
            throw toTokenException(exception);
        } catch (RestClientException exception) {
            throw unavailable("카카오 토큰 요청이 실패했습니다", exception);
        }
        if (payload == null || !StringUtils.hasText(payload.accessToken())) {
            throw new KakaoUnavailableException("카카오 토큰 응답이 비어 있습니다.");
        }
        return payload.accessToken();
    }

    private KakaoUser fetchUser(String accessToken) {
        KakaoUserPayload payload;
        try {
            payload = kakaoRestClient.get()
                    .uri(properties.userUrl())
                    .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + accessToken)
                    .retrieve()
                    .body(KakaoUserPayload.class);
        } catch (RestClientException exception) {
            throw unavailable("카카오 사용자 정보 요청이 실패했습니다", exception);
        }
        if (payload == null || payload.id() == null) {
            throw new KakaoUnavailableException("카카오 사용자 정보 응답이 비어 있습니다.");
        }
        return payload.toKakaoUser();
    }

    private RuntimeException toTokenException(HttpClientErrorException exception) {
        KakaoErrorPayload error = readError(exception);
        if (error.isInvalidGrant()) {
            return new KakaoAuthenticationException("카카오 인가 코드가 유효하지 않습니다.");
        }
        log.warn("카카오 토큰 요청이 거절됐습니다: {} {}", exception.getStatusCode().value(), error.errorCode());
        return new KakaoUnavailableException("카카오 토큰 요청이 거절됐습니다.");
    }

    private KakaoErrorPayload readError(HttpClientErrorException exception) {
        try {
            KakaoErrorPayload error = exception.getResponseBodyAs(KakaoErrorPayload.class);
            return error == null ? new KakaoErrorPayload("", "") : error;
        } catch (RestClientException | IllegalStateException unreadable) {
            return new KakaoErrorPayload("", "");
        }
    }

    private KakaoUnavailableException unavailable(String message, RestClientException exception) {
        log.warn("{}: {}", message, exception.getClass().getSimpleName());
        return new KakaoUnavailableException(message + ".");
    }
}
