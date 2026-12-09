package com.portfolio.ecommerce.catalog.repository;

import com.portfolio.ecommerce.catalog.entity.ProductImage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ProductImageRepository extends JpaRepository<ProductImage, UUID> {

    Optional<ProductImage> findByIdAndProductId(UUID id, UUID productId);
}
