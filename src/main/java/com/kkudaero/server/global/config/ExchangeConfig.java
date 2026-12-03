package com.kkudaero.server.global.config;

import java.time.Clock;
import java.time.Duration;

import com.kkudaero.server.infra.exchange.ExchangeProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.ClientHttpRequestFactorySettings;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
@EnableConfigurationProperties(ExchangeProperties.class)
public class ExchangeConfig {

    private static final Duration STORED_TIME_PRECISION = Duration.ofNanos(1_000);

    @Bean
    public Clock clock() {
        return Clock.tick(Clock.systemUTC(), STORED_TIME_PRECISION);
    }

    @Bean
    public RestClient exchangeRestClient(RestClient.Builder builder, ExchangeProperties properties) {
        ClientHttpRequestFactorySettings settings = ClientHttpRequestFactorySettings.defaults()
                .withConnectTimeout(properties.connectTimeout())
                .withReadTimeout(properties.readTimeout());
        return builder.requestFactory(ClientHttpRequestFactoryBuilder.detect().build(settings)).build();
    }
}
