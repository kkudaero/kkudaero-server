package com.kkudaero.server.domain.manual.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kkudaero.server.domain.manual.entity.CustomerNotice;
import com.kkudaero.server.domain.manual.entity.Manual;
import com.kkudaero.server.domain.manual.entity.ManualSituation;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;

class ManualRepositoryTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void 파일의_순서와_상관없이_상황_순서대로_돌려준다() throws Exception {
        List<Manual> reversed = Arrays.stream(ManualSituation.values())
                .map(ManualRepositoryTest::manual)
                .toList()
                .reversed();

        ManualRepository repository = repositoryOf(reversed);

        assertThat(repository.findAll()).extracting(Manual::situation).containsExactly(ManualSituation.values());
        assertThat(repository.getBySituation(ManualSituation.DELIVERY_DELAY).situation())
                .isEqualTo(ManualSituation.DELIVERY_DELAY);
    }

    @Test
    void 빠진_상황이_있으면_만들_때_실패한다() {
        List<Manual> withoutFirst = Arrays.stream(ManualSituation.values())
                .skip(1)
                .map(ManualRepositoryTest::manual)
                .toList();

        assertThatThrownBy(() -> repositoryOf(withoutFirst))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining(ManualSituation.values()[0].name());
    }

    @Test
    void 같은_상황이_두_번_있으면_만들_때_실패한다() {
        Manual duplicated = manual(ManualSituation.CUSTOMS_HOLD);

        assertThatThrownBy(() -> repositoryOf(List.of(duplicated, duplicated)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining(ManualSituation.CUSTOMS_HOLD.name());
    }

    private ManualRepository repositoryOf(List<Manual> manuals) throws JsonProcessingException {
        byte[] content = objectMapper.writeValueAsString(manuals).getBytes(StandardCharsets.UTF_8);
        return new ManualRepository(new ManualProperties(new ByteArrayResource(content)), objectMapper);
    }

    private static Manual manual(ManualSituation situation) {
        return new Manual(
                situation,
                "제목",
                "설명",
                List.of("할 일"),
                List.of(new CustomerNotice("때", "문구")),
                List.of(),
                false
        );
    }
}
