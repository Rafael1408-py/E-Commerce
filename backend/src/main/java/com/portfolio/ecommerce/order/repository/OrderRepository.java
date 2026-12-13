package com.portfolio.ecommerce.order.repository;

import com.portfolio.ecommerce.order.entity.Order;
import com.portfolio.ecommerce.order.entity.OrderStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface OrderRepository extends JpaRepository<Order, UUID>, JpaSpecificationExecutor<Order> {

    /** Replay idempotente: carrega os itens para montar a resposta completa. */
    @EntityGraph(attributePaths = "items")
    Optional<Order> findByUserIdAndIdempotencyKey(UUID userId, String idempotencyKey);

    @EntityGraph(attributePaths = "items")
    Optional<Order> findByIdAndUserId(UUID id, UUID userId);

    /**
     * Bloqueia a linha do pedido para cancelamento. O lock é aplicado apenas na tabela orders;
     * os itens são carregados preguiçosamente dentro da mesma transação.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from Order o where o.id = :id and o.user.id = :userId")
    Optional<Order> findForUpdateByIdAndUserId(@Param("id") UUID id, @Param("userId") UUID userId);

    /** Lock usado pelos consumidores de pagamento, que não têm usuário na mensagem. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from Order o where o.id = :id")
    Optional<Order> findForUpdateById(@Param("id") UUID id);

    /** Pedidos vencidos, travados para que duas instâncias não liberem o mesmo estoque. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<Order> findByStatusAndCreatedAtBefore(OrderStatus status, Instant cutoff);

    Page<Order> findByUserId(UUID userId, Pageable pageable);

    /** Detalhe administrativo com o cliente carregado junto (itens/histórico vêm por batch fetch). */
    @EntityGraph(attributePaths = "user")
    @Query("select o from Order o where o.id = :id")
    Optional<Order> findForAdminById(@Param("id") UUID id);

    @EntityGraph(attributePaths = "user")
    List<Order> findTop5ByOrderByCreatedAtDesc();
}
