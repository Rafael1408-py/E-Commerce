package com.portfolio.ecommerce.cart.mapper;

import com.portfolio.ecommerce.cart.dto.CartItemResponse;
import com.portfolio.ecommerce.cart.dto.CartResponse;
import com.portfolio.ecommerce.cart.entity.Cart;
import com.portfolio.ecommerce.cart.entity.CartItem;
import com.portfolio.ecommerce.catalog.entity.Product;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/** Conversor manual entre o carrinho e seus DTOs, sempre recalculando preços e totais. */
@Component
public class CartMapper {

    public CartResponse toResponse(Cart cart) {
        List<CartItemResponse> items = cart.getItems().stream()
                .map(this::toItemResponse)
                .toList();

        int totalItems = items.stream().mapToInt(CartItemResponse::quantity).sum();
        BigDecimal subtotal = items.stream()
                .map(CartItemResponse::lineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        return new CartResponse(
                cart.getId(),
                items,
                totalItems,
                subtotal,
                subtotal,
                cart.getUpdatedAt());
    }

    private CartItemResponse toItemResponse(CartItem item) {
        Product product = item.getProduct();
        BigDecimal lineTotal = product.getPrice()
                .multiply(BigDecimal.valueOf(item.getQuantity()))
                .setScale(2, RoundingMode.HALF_UP);
        boolean available = product.isActive() && product.getAvailableStock() >= item.getQuantity();

        return new CartItemResponse(
                item.getId(),
                product.getId(),
                product.getName(),
                product.getSlug(),
                primaryImageUrl(product),
                product.getPrice(),
                item.getQuantity(),
                lineTotal,
                product.getAvailableStock(),
                product.isActive(),
                available);
    }

    private static String primaryImageUrl(Product product) {
        return product.getImages().isEmpty() ? null : product.getImages().get(0).getUrl();
    }
}
