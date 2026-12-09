package com.portfolio.ecommerce.catalog.repository;

import com.portfolio.ecommerce.catalog.entity.Product;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProductRepository extends JpaRepository<Product, UUID>, JpaSpecificationExecutor<Product> {

    boolean existsBySkuIgnoreCase(String sku);

    boolean existsBySlug(String slug);

    boolean existsByCategoryId(UUID categoryId);

    Optional<Product> findBySlug(String slug);

    @EntityGraph(attributePaths = {"category", "images"})
    Optional<Product> findBySlugAndActiveTrue(String slug);

    @EntityGraph(attributePaths = {"category", "images"})
    Optional<Product> findWithDetailsById(UUID id);

    @EntityGraph(attributePaths = "category")
    List<Product> findTop12ByActiveTrueAndFeaturedTrueOrderByCreatedAtDesc();

    @Override
    Page<Product> findAll(Specification<Product> spec, Pageable pageable);
}
