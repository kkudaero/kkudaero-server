package com.kkudaero.server.domain.manual.repository;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.core.io.Resource;

@ConfigurationProperties(prefix = "kkudaero.manual")
public record ManualProperties(Resource contentLocation) {
}
