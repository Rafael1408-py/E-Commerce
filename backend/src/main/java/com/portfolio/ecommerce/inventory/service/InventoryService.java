package com.portfolio.ecommerce.inventory.service;

import com.portfolio.ecommerce.catalog.repository.ProductRepository;
import com.portfolio.ecommerce.inventory.entity.StockMovement;
import com.portfolio.ecommerce.inventory.entity.StockMovementType;
import com.portfolio.ecommerce.inventory.repository.StockMovementRepository;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

/**
 * Operações de estoque. As reservas usam UPDATE condicional atômico no banco, então duas compras
 * simultâneas nunca vendem acima do disponível. Deve ser chamado dentro de uma transação existente
 * (checkout/cancelamento/edição de produto) para que a movimentação e o efeito sejam atômicos.
 */
@Service
public class InventoryService {

    private final ProductRepository productRepository;
    private final StockMovementRepository stockMovementRepository;
    private final Clock clock;

    public InventoryService(ProductRepository productRepository,
                            StockMovementRepository stockMovementRepository,
                            Clock clock) {
        this.productRepository = productRepository;
        this.stockMovementRepository = stockMovementRepository;
        this.clock = clock;
    }

    /** Tenta reservar a quantidade; false significa que o estoque disponível acabou. */
    public boolean reserve(UUID productId, int quantity, UUID orderId) {
        requirePositive(quantity);
        Instant now = clock.instant();
        if (productRepository.reserveStock(productId, quantity, now) == 0) {
            return false;
        }
        stockMovementRepository.save(
                new StockMovement(null, productId, orderId, StockMovementType.RESERVE, quantity, now));
        return true;
    }

    /** Devolve unidades reservadas (cancelamento, recusa ou expiração). */
    public void release(UUID productId, int quantity, UUID orderId) {
        requirePositive(quantity);
        Instant now = clock.instant();
        if (productRepository.releaseStock(productId, quantity, now) == 0) {
            throw new IllegalStateException(
                    "Estoque reservado insuficiente para liberar o pedido " + orderId);
        }
        stockMovementRepository.save(
                new StockMovement(null, productId, orderId, StockMovementType.RELEASE, quantity, now));
    }

    /** Baixa definitiva após pagamento aprovado: sai do físico e da reserva ao mesmo tempo. */
    public void commit(UUID productId, int quantity, UUID orderId) {
        requirePositive(quantity);
        Instant now = clock.instant();
        if (productRepository.commitStock(productId, quantity, now) == 0) {
            throw new IllegalStateException(
                    "Reserva inconsistente ao confirmar o pagamento do pedido " + orderId);
        }
        stockMovementRepository.save(
                new StockMovement(null, productId, orderId, StockMovementType.COMMIT, quantity, now));
    }

    /**
     * Devolve ao estoque físico unidades de um pedido pago cancelado.
     * Registrado como ADJUST porque a reserva já havia sido convertida em baixa (COMMIT).
     */
    public void restock(UUID productId, int quantity, UUID orderId) {
        requirePositive(quantity);
        Instant now = clock.instant();
        if (productRepository.restockProduct(productId, quantity, now) == 0) {
            throw new IllegalStateException("Produto não encontrado para devolver estoque do pedido " + orderId);
        }
        stockMovementRepository.save(
                new StockMovement(null, productId, orderId, StockMovementType.ADJUST, quantity, now));
    }

    /** Ajuste manual feito pelo catálogo; quantityDelta pode ser negativo. */
    public void recordAdjustment(UUID productId, int quantityDelta) {
        if (quantityDelta == 0) {
            return;
        }
        stockMovementRepository.save(new StockMovement(
                null, productId, null, StockMovementType.ADJUST, quantityDelta, clock.instant()));
    }

    private static void requirePositive(int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("A quantidade de estoque deve ser positiva");
        }
    }
}
