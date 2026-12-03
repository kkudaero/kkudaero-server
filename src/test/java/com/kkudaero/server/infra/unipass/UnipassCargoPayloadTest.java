package com.kkudaero.server.infra.unipass;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

class UnipassCargoPayloadTest {

    private static final String SINGLE_CARGO_RESPONSE = "unipass/cargo-single.xml";

    @Test
    void 실제_응답_모양에서_화물_요약을_읽는다() throws IOException {
        UnipassCargoPayload payload = parse(SINGLE_CARGO_RESPONSE);

        assertThat(payload.isError()).isFalse();
        assertThat(payload.hasMultipleCargos()).isFalse();
        assertThat(payload.notice()).isEmpty();
        assertThat(payload.summaries()).containsExactly(new UnipassCargoPayload.Summary(
                "26ZZ000001I00000001", "통관목록심사완료", "반출완료", "20260502145524", "20260501"
        ));
    }

    @Test
    void 화물이_한_건이면_결과_건수는_이력_행_수다() throws IOException {
        UnipassCargoPayload payload = parse(SINGLE_CARGO_RESPONSE);

        assertThat(payload.totalCount()).isEqualTo(payload.details().size());
    }

    @Test
    void 이력은_받은_순서대로_읽고_줄바꿈만_있는_필드는_빈_값으로_읽는다() throws IOException {
        UnipassCargoPayload payload = parse(SINGLE_CARGO_RESPONSE);

        assertThat(payload.details()).extracting(UnipassCargoPayload.Detail::cargTrcnRelaBsopTpcd)
                .containsExactly("반출신고", "반입신고", "입항보고 제출");
        assertThat(payload.details().getFirst()).isEqualTo(new UnipassCargoPayload.Detail(
                "반출신고", "20260502145524", "지정장치장(특송물류센터)_예시물류 주식회사", "목록통관특송물품 반출"
        ));
        assertThat(payload.details().getLast()).isEqualTo(new UnipassCargoPayload.Detail(
                "입항보고 제출", "20260501204756", "", ""
        ));
    }

    private static UnipassCargoPayload parse(String path) throws IOException {
        return UnipassCargoPayload.parse(new ClassPathResource(path).getContentAsByteArray());
    }
}
