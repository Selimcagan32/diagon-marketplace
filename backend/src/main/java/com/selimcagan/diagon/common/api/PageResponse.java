package com.selimcagan.diagon.common.api;

import org.springframework.data.domain.Page;

import java.util.List;

/**
 * Sayfalı liste cevabı. Spring Data'nın Page nesnesi doğrudan JSON'a çevrilmez;
 * istemcinin ihtiyaç duyduğu alanlar sabit bir biçimde döner.
 */
public record PageResponse<T>(List<T> content, int page, int size, long totalElements, int totalPages) {

    public static <T> PageResponse<T> from(Page<T> page) {
        return new PageResponse<>(page.getContent(), page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages());
    }
}
