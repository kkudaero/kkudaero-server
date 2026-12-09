package com.kkudaero.server.infra.kakao;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("kkudaero.kakao")
public record KakaoProperties(
        String tokenUrl,
        String userUrl,
        String unlinkUrl,
        String restApiKey,
        String clientSecret,
        String adminKey,
        Duration connectTimeout,
        Duration readTimeout
) {

    public KakaoProperties {
        restApiKey = strip(restApiKey);
        clientSecret = strip(clientSecret);
        adminKey = strip(adminKey);
    }

    private static String strip(String value) {
        return value == null ? "" : value.strip();
    }
}
