package com.kkudaero.server.global.config;

import com.kkudaero.server.domain.manual.repository.ManualProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(ManualProperties.class)
public class ManualConfig {
}
