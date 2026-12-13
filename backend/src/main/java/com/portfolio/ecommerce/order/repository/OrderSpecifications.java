package com.portfolio.ecommerce.order.repository;

import com.portfolio.ecommerce.order.entity.Order;
import com.portfolio.ecommerce.order.entity.OrderStatus;
import com.portfolio.ecommerce.user.entity.User;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Filtros dinâmicos da listagem administrativa de pedidos. */
public final class OrderSpecifications {

    private OrderSpecifications() {
    }

    public static Specification<Order> filter(OrderStatus status, Instant start, Instant end, String q) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (start != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), start));
            }
            if (end != null) {
                predicates.add(cb.lessThan(root.get("createdAt"), end));
            }
            if (q != null && !q.isBlank()) {
                String pattern = "%" + q.trim().toLowerCase(Locale.ROOT) + "%";
                Join<Order, User> user = root.join("user");
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("orderNumber")), pattern),
                        cb.like(cb.lower(user.get("name")), pattern),
                        cb.like(cb.lower(user.get("email")), pattern)));
            }

            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }
}
