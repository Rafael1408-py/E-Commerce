package com.portfolio.ecommerce.catalog.repository;

import com.portfolio.ecommerce.catalog.entity.Product;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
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

    /**
     * Reserva atômica: só atualiza quando o produto está ativo e ainda há estoque disponível.
     * Retorna 0 quando a condição falha (estoque esgotado ou produto inativo).
     */
    @Modifying(flushAutomatically = true)
    @Query("""
            update Product p
               set p.stockReserved = p.stockReserved + :quantity,
                   p.version = p.version + 1,
                   p.updatedAt = :now
             where p.id = :productId
               and p.active = true
               and p.stockOnHand - p.stockReserved >= :quantity
            """)
    int reserveStock(@Param("productId") UUID productId,
                     @Param("quantity") int quantity,
                     @Param("now") Instant now);

    /** Libera uma reserva existente; retorna 0 se o estoque reservado for inconsistente. */
    @Modifying(flushAutomatically = true)
    @Query("""
            update Product p
               set p.stockReserved = p.stockReserved - :quantity,
                   p.version = p.version + 1,
                   p.updatedAt = :now
             where p.id = :productId
               and p.stockReserved >= :quantity
            """)
    int releaseStock(@Param("productId") UUID productId,
                     @Param("quantity") int quantity,
                     @Param("now") Instant now);

    /**
     * Converte a reserva em baixa definitiva após o pagamento aprovado.
     * A condição garante que on_hand e reserved continuem consistentes.
     */
    @Modifying(flushAutomatically = true)
    @Query("""
            update Product p
               set p.stockOnHand = p.stockOnHand - :quantity,
                   p.stockReserved = p.stockReserved - :quantity,
                   p.version = p.version + 1,
                   p.updatedAt = :now
             where p.id = :productId
               and p.stockReserved >= :quantity
               and p.stockOnHand >= :quantity
            """)
    int commitStock(@Param("productId") UUID productId,
                    @Param("quantity") int quantity,
                    @Param("now") Instant now);

    /** Devolve ao estoque físico unidades de um pedido pago que foi cancelado. */
    @Modifying(flushAutomatically = true)
    @Query("""
            update Product p
               set p.stockOnHand = p.stockOnHand + :quantity,
                   p.version = p.version + 1,
                   p.updatedAt = :now
             where p.id = :productId
            """)
    int restockProduct(@Param("productId") UUID productId,
                       @Param("quantity") int quantity,
                       @Param("now") Instant now);
}
