package com.kkudaero.server.domain.manual.service;

import java.util.List;

import com.kkudaero.server.domain.manual.dto.ManualResponse;
import com.kkudaero.server.domain.manual.dto.ManualSummaryResponse;
import com.kkudaero.server.domain.manual.entity.ManualSituation;
import com.kkudaero.server.domain.manual.repository.ManualRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ManualService {

    private final ManualRepository manualRepository;

    public List<ManualSummaryResponse> getManuals() {
        return manualRepository.findAll().stream().map(ManualSummaryResponse::from).toList();
    }

    public ManualResponse getManual(ManualSituation situation) {
        return ManualResponse.from(manualRepository.getBySituation(situation));
    }
}
