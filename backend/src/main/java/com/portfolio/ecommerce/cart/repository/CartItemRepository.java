package com.portfolio.ecommerce.cart.repository;

import com.portfolio.ecommerce.cart.entity.CartItem;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface CartItemRepository extends JpaRepository<CartItem, UUID> {

    @EntityGraph(attributePaths = {"product", "product.category"})
    Optional<CartItem> findByIdAndCartId(UUID id, UUID cartId);
}
