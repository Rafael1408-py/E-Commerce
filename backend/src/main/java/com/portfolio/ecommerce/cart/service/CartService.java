package com.portfolio.ecommerce.cart.service;

import com.portfolio.ecommerce.cart.dto.AddCartItemRequest;
import com.portfolio.ecommerce.cart.dto.CartResponse;
import com.portfolio.ecommerce.cart.dto.UpdateCartItemRequest;
import com.portfolio.ecommerce.cart.entity.Cart;
import com.portfolio.ecommerce.cart.entity.CartItem;
import com.portfolio.ecommerce.cart.mapper.CartMapper;
import com.portfolio.ecommerce.cart.repository.CartItemRepository;
import com.portfolio.ecommerce.cart.repository.CartRepository;
import com.portfolio.ecommerce.catalog.entity.Product;
import com.portfolio.ecommerce.catalog.repository.ProductRepository;
import com.portfolio.ecommerce.common.exception.ConflictException;
import com.portfolio.ecommerce.common.exception.ResourceNotFoundException;
import com.portfolio.ecommerce.user.entity.User;
import com.portfolio.ecommerce.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

/**
 * Regras do carrinho persistente. O carrinho guarda produto e quantidade; preço, subtotal e
 * disponibilidade são sempre calculados a partir do estado atual do produto.
 */
@Service
public class CartService {

    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final CartMapper cartMapper;

    public CartService(CartRepository cartRepository,
                       CartItemRepository cartItemRepository,
                       ProductRepository productRepository,
                       UserRepository userRepository,
                       CartMapper cartMapper) {
        this.cartRepository = cartRepository;
        this.cartItemRepository = cartItemRepository;
        this.productRepository = productRepository;
        this.userRepository = userRepository;
        this.cartMapper = cartMapper;
    }

    @Transactional(readOnly = true)
    public CartResponse getCart(UUID userId) {
        return cartRepository.findByUserId(userId)
                .map(cartMapper::toResponse)
                .orElseGet(CartResponse::empty);
    }

    @Transactional
    public CartResponse addItem(UUID userId, AddCartItemRequest request) {
        Product product = productRepository.findWithDetailsById(request.productId())
                .orElseThrow(() -> new ResourceNotFoundException("Produto não encontrado"));

        Cart cart = getOrCreateCart(userId);
        CartItem existing = cart.findItemByProductId(product.getId());
        Instant now = Instant.now();

        if (existing != null) {
            int newQuantity = Math.addExact(existing.getQuantity(), request.quantity());
            ensureAvailable(product, newQuantity);
            existing.setQuantity(newQuantity);
            existing.setUpdatedAt(now);
        } else {
            ensureAvailable(product, request.quantity());
            cart.addItem(new CartItem(null, cart, product, request.quantity(), now, now));
        }

        cart.setUpdatedAt(now);
        return cartMapper.toResponse(cartRepository.save(cart));
    }

    @Transactional
    public CartResponse updateItem(UUID userId, UUID itemId, UpdateCartItemRequest request) {
        Cart cart = findCart(userId);
        CartItem item = findItem(cart, itemId);
        ensureAvailable(item.getProduct(), request.quantity());

        item.setQuantity(request.quantity());
        item.setUpdatedAt(Instant.now());
        cart.setUpdatedAt(Instant.now());
        return cartMapper.toResponse(cartRepository.save(cart));
    }

    @Transactional
    public CartResponse removeItem(UUID userId, UUID itemId) {
        Cart cart = findCart(userId);
        CartItem item = findItem(cart, itemId);

        cart.removeItem(item);
        cart.setUpdatedAt(Instant.now());
        return cartMapper.toResponse(cartRepository.save(cart));
    }

    @Transactional
    public CartResponse clear(UUID userId) {
        Cart cart = cartRepository.findByUserId(userId).orElse(null);
        if (cart == null) {
            return CartResponse.empty();
        }

        cart.clearItems();
        cart.setUpdatedAt(Instant.now());
        return cartMapper.toResponse(cartRepository.save(cart));
    }

    private Cart getOrCreateCart(UUID userId) {
        return cartRepository.findByUserId(userId).orElseGet(() -> {
            User user = userRepository.findById(userId)
                    .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado"));
            Instant now = Instant.now();
            return cartRepository.save(new Cart(null, user, now, now));
        });
    }

    private Cart findCart(UUID userId) {
        return cartRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Carrinho não encontrado"));
    }

    private CartItem findItem(Cart cart, UUID itemId) {
        return cartItemRepository.findByIdAndCartId(itemId, cart.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Item do carrinho não encontrado"));
    }

    private static void ensureAvailable(Product product, int quantity) {
        if (!product.isActive()) {
            throw new ConflictException("Produto indisponível no momento");
        }
        if (product.getAvailableStock() <= 0) {
            throw new ConflictException("Produto sem estoque");
        }
        if (product.getAvailableStock() < quantity) {
            throw new ConflictException("Quantidade indisponível em estoque");
        }
    }
}
