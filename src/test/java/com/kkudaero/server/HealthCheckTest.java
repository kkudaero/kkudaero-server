package com.kkudaero.server;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kkudaero.server.support.SellerTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class HealthCheckTest {

    private static final String HEALTH_PATH = "/actuator/health";
    private static final String ENV_PATH = "/actuator/env";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void 상태_확인은_인증_없이_조회되고_상태만_돌려준다() throws Exception {
        mockMvc.perform(get(HEALTH_PATH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components").doesNotExist());
    }

    @Test
    void 다른_actuator_주소는_로그인해도_열리지_않는다() throws Exception {
        String accessToken = SellerTestSupport.signUpAndLogin(mockMvc, objectMapper, "seller@example.com");

        mockMvc.perform(get(ENV_PATH)).andExpect(status().isUnauthorized());
        mockMvc.perform(get(ENV_PATH)
                        .header(HttpHeaders.AUTHORIZATION, SellerTestSupport.BEARER_PREFIX + accessToken))
                .andExpect(status().isNotFound());
    }
}
