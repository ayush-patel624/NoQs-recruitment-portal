package com.noqs.hireflow.common.response;

import java.util.List;
import org.springframework.data.domain.Page;

/** Standard list envelope: {items, page, size, total}. */
public record PageResponse<T>(List<T> items, int page, int size, long total) {
    public static <T> PageResponse<T> of(Page<T> p) {
        return new PageResponse<>(p.getContent(), p.getNumber(), p.getSize(), p.getTotalElements());
    }
}