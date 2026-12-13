package com.portfolio.ecommerce.catalog.mapper;

import com.portfolio.ecommerce.catalog.dto.ProductImageResponse;
import com.portfolio.ecommerce.catalog.dto.ProductResponse;
import com.portfolio.ecommerce.catalog.dto.ProductSummaryResponse;
import com.portfolio.ecommerce.catalog.entity.Product;
import com.portfolio.ecommerce.catalog.entity.ProductImage;
import org.springframework.stereotype.Component;

import java.util.List;

/** Conversor manual entre entidade Product e seus DTOs. */
@Component
public class ProductMapper {

    private final CategoryMapper categoryMapper;

    public ProductMapper(CategoryMapper categoryMapper) {
        this.categoryMapper = categoryMapper;
    }

    public ProductSummaryResponse toSummary(Product product) {
        return new ProductSummaryResponse(
                product.getId(),
                product.getSku(),
                product.getName(),
                product.getSlug(),
                product.getPrice(),
                product.getAvailableStock(),
                product.getCategory().getName(),
                product.getCategory().getSlug(),
                product.isActive(),
                product.isFeatured(),
                primaryImageUrl(product));
    }

    public ProductResponse toResponse(Product product) {
        List<ProductImageResponse> images = product.getImages().stream()
                .map(this::toImageResponse)
                .toList();
        return new ProductResponse(
                product.getId(),
                product.getSku(),
                product.getName(),
                product.getSlug(),
                product.getDescription(),
                product.getPrice(),
                product.getStockOnHand(),
                product.getStockReserved(),
                product.getAvailableStock(),
                categoryMapper.toResponse(product.getCategory()),
                product.isActive(),
                product.isFeatured(),
                images);
    }

    public ProductImageResponse toImageResponse(ProductImage image) {
        return new ProductImageResponse(
                image.getId(),
                image.getUrl(),
                image.getAltText(),
                image.getPosition());
    }

    private static String primaryImageUrl(Product product) {
        return product.getImages().isEmpty() ? null : product.getImages().get(0).getUrl();
    }
}
