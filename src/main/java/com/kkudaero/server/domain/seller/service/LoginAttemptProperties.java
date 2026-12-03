package com.kkudaero.server.domain.seller.service;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("kkudaero.login-attempt")
public record LoginAttemptProperties(int maxFailures, Duration lockDuration, Duration retention) {
}
