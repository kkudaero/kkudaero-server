package com.kkudaero.server.domain.manual.controller;

import java.util.List;

import com.kkudaero.server.domain.manual.dto.ManualResponse;
import com.kkudaero.server.domain.manual.dto.ManualSummaryResponse;
import com.kkudaero.server.domain.manual.entity.ManualSituation;
import com.kkudaero.server.domain.manual.service.ManualService;
import com.kkudaero.server.global.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/manuals")
@RequiredArgsConstructor
@Tag(name = "Manual", description = "상황별 대응 매뉴얼과 고객 안내 문구")
public class ManualController {

    private final ManualService manualService;

    @GetMapping
    @Operation(summary = "매뉴얼 목록 조회", description = "상황별 매뉴얼의 이름과 한 줄 설명을 돌려줍니다.")
    public ApiResponse<List<ManualSummaryResponse>> getManuals() {
        return ApiResponse.success(manualService.getManuals());
    }

    @GetMapping("/{situation}")
    @Operation(
            summary = "매뉴얼 상세 조회",
            description = "상황에 맞는 대응 순서와 고객 안내 문구를 돌려줍니다. isReviewed가 false면 검수 전 초안입니다."
    )
    public ApiResponse<ManualResponse> getManual(@PathVariable ManualSituation situation) {
        return ApiResponse.success(manualService.getManual(situation));
    }
}
