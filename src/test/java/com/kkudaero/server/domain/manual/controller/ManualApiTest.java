package com.kkudaero.server.domain.manual.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kkudaero.server.domain.manual.entity.ManualSituation;
import com.kkudaero.server.global.error.GlobalErrorCode;
import com.kkudaero.server.support.SellerTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ManualApiTest {

    private static final String MANUALS_PATH = "/api/v1/manuals";
    private static final String MANUAL_PATH = "/api/v1/manuals/{situation}";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private String accessToken;

    @BeforeEach
    void setUp() throws Exception {
        accessToken = SellerTestSupport.signUpAndLogin(mockMvc, objectMapper, "seller@example.com");
    }

    @Test
    void 목록은_모든_상황을_정해진_순서로_돌려주고_본문은_담지_않는다() throws Exception {
        ManualSituation[] situations = ManualSituation.values();

        getWithToken(MANUALS_PATH)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(situations.length))
                .andExpect(jsonPath("$.data[0].situation").value(situations[0].name()))
                .andExpect(jsonPath("$.data[0].title").isNotEmpty())
                .andExpect(jsonPath("$.data[0].summary").isNotEmpty())
                .andExpect(jsonPath("$.data[0].isReviewed").isBoolean())
                .andExpect(jsonPath("$.data[0].steps").doesNotExist())
                .andExpect(jsonPath("$.data[%d].situation", situations.length - 1)
                        .value(situations[situations.length - 1].name()));
    }

    @ParameterizedTest
    @EnumSource(ManualSituation.class)
    void 모든_상황의_상세에는_대응_순서와_고객_안내_문구가_있다(ManualSituation situation) throws Exception {
        getWithToken(MANUAL_PATH, situation.name())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.situation").value(situation.name()))
                .andExpect(jsonPath("$.data.title").isNotEmpty())
                .andExpect(jsonPath("$.data.steps").isNotEmpty())
                .andExpect(jsonPath("$.data.customerNotices[0].title").isNotEmpty())
                .andExpect(jsonPath("$.data.customerNotices[0].body").isNotEmpty())
                .andExpect(jsonPath("$.data.sources").isArray())
                .andExpect(jsonPath("$.data.isReviewed").isBoolean());
    }

    @Test
    void 없는_상황을_조회하면_400을_받는다() throws Exception {
        getWithToken(MANUAL_PATH, "UNKNOWN")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(GlobalErrorCode.INVALID_REQUEST.name()));
    }

    @Test
    void 토큰_없이_조회하면_401을_받는다() throws Exception {
        mockMvc.perform(get(MANUALS_PATH))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(GlobalErrorCode.UNAUTHORIZED.name()));
        mockMvc.perform(get(MANUAL_PATH, ManualSituation.CUSTOMS_HOLD.name()))
                .andExpect(status().isUnauthorized());
    }

    private ResultActions getWithToken(String path, Object... uriVariables) throws Exception {
        return mockMvc.perform(get(path, uriVariables)
                .header(HttpHeaders.AUTHORIZATION, SellerTestSupport.BEARER_PREFIX + accessToken));
    }
}
