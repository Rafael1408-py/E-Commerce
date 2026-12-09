package com.portfolio.ecommerce.catalog.repository;

import com.portfolio.ecommerce.catalog.dto.ProductSearchCriteria;
import com.portfolio.ecommerce.catalog.entity.Category;
import com.portfolio.ecommerce.catalog.entity.Product;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Filtros dinâmicos do catálogo (busca trigram por nome/descrição, categoria, preço e flags). */
public final class ProductSpecifications {

    private ProductSpecifications() {
    }

    public static Specification<Product> filter(ProductSearchCriteria criteria) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (criteria.active() != null) {
                predicates.add(cb.equal(root.get("active"), criteria.active()));
            }

            if (hasText(criteria.q())) {
                String pattern = "%" + criteria.q().trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("name")), pattern),
                        cb.like(cb.lower(root.get("description")), pattern)));
            }

            if (hasText(criteria.categorySlug())) {
                Join<Product, Category> category = root.join("category", JoinType.INNER);
                predicates.add(cb.equal(category.get("slug"), criteria.categorySlug()));
            }

            if (criteria.minPrice() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("price"), criteria.minPrice()));
            }

            if (criteria.maxPrice() != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("price"), criteria.maxPrice()));
            }

            if (criteria.featured() != null) {
                predicates.add(cb.equal(root.get("featured"), criteria.featured()));
            }

            return predicates.isEmpty()
                    ? cb.conjunction()
                    : cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
