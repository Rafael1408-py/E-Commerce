package com.portfolio.ecommerce.catalog.controller;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/** Traduz os parâmetros de paginação/ordenação da API em um Pageable seguro. */
final class CatalogPageBuilder {

    private static final int MAX_SIZE = 60;

    private CatalogPageBuilder() {
    }

    static Pageable pageable(int page, int size, String sort) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_SIZE);

        Sort resolved = switch (sort == null ? "" : sort) {
            case "price-asc" -> Sort.by(Sort.Order.asc("price"));
            case "price-desc" -> Sort.by(Sort.Order.desc("price"));
            case "name-asc" -> Sort.by(Sort.Order.asc("name"));
            case "name-desc" -> Sort.by(Sort.Order.desc("name"));
            case "oldest" -> Sort.by(Sort.Order.asc("createdAt"));
            default -> Sort.by(Sort.Order.desc("createdAt"));
        };

        return PageRequest.of(safePage, safeSize, resolved.and(Sort.by("id")));
    }
}
