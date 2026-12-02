package com.kkudaero.server.domain.manual.entity;

import java.util.List;

public record Manual(
        ManualSituation situation,
        String title,
        String summary,
        List<String> steps,
        List<CustomerNotice> customerNotices,
        List<ManualSource> sources,
        boolean isReviewed
) {

    public Manual {
        steps = List.copyOf(steps);
        customerNotices = List.copyOf(customerNotices);
        sources = List.copyOf(sources);
    }
}
