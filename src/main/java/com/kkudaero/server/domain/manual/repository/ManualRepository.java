package com.kkudaero.server.domain.manual.repository;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kkudaero.server.domain.manual.entity.Manual;
import com.kkudaero.server.domain.manual.entity.ManualSituation;
import org.springframework.stereotype.Repository;

@Repository
public class ManualRepository {

    private final Map<ManualSituation, Manual> manuals;

    public ManualRepository(ManualProperties properties, ObjectMapper objectMapper) {
        this.manuals = toMap(read(properties, objectMapper));
    }

    public List<Manual> findAll() {
        return Arrays.stream(ManualSituation.values()).map(this::getBySituation).toList();
    }

    public Manual getBySituation(ManualSituation situation) {
        return manuals.get(situation);
    }

    private static List<Manual> read(ManualProperties properties, ObjectMapper objectMapper) {
        try (InputStream inputStream = properties.contentLocation().getInputStream()) {
            return objectMapper.readValue(inputStream, new TypeReference<>() {
            });
        } catch (IOException exception) {
            throw new UncheckedIOException("매뉴얼 내용 파일을 읽지 못했습니다.", exception);
        }
    }

    private static Map<ManualSituation, Manual> toMap(List<Manual> loaded) {
        Map<ManualSituation, Manual> manuals = new EnumMap<>(ManualSituation.class);
        for (Manual manual : loaded) {
            if (manuals.put(manual.situation(), manual) != null) {
                throw new IllegalStateException("매뉴얼 내용 파일에 같은 상황이 두 번 있습니다: " + manual.situation());
            }
        }
        List<ManualSituation> missing = Arrays.stream(ManualSituation.values())
                .filter(situation -> !manuals.containsKey(situation))
                .toList();
        if (!missing.isEmpty()) {
            throw new IllegalStateException("매뉴얼 내용 파일에 빠진 상황이 있습니다: " + missing);
        }
        return manuals;
    }
}
