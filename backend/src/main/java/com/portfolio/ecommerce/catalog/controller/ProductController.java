package com.portfolio.ecommerce.catalog.controller;

import com.portfolio.ecommerce.catalog.dto.ProductResponse;
import com.portfolio.ecommerce.catalog.dto.ProductSearchCriteria;
import com.portfolio.ecommerce.catalog.dto.ProductSummaryResponse;
import com.portfolio.ecommerce.catalog.service.ProductService;
import com.portfolio.ecommerce.common.dto.PageResponse;
import jakarta.validation.constraints.DecimalMin;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

/** Catálogo público: listagem com filtros, destaques e detalhe por slug. */
@Validated
@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping
    public ResponseEntity<PageResponse<ProductSummaryResponse>> list(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) @DecimalMin(value = "0.00", message = "O preço mínimo não pode ser negativo") BigDecimal minPrice,
            @RequestParam(required = false) @DecimalMin(value = "0.00", message = "O preço máximo não pode ser negativo") BigDecimal maxPrice,
            @RequestParam(required = false) Boolean featured,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size,
            @RequestParam(defaultValue = "newest") String sort) {

        ProductSearchCriteria criteria = new ProductSearchCriteria(
                q, category, minPrice, maxPrice, featured, Boolean.TRUE);
        return ResponseEntity.ok(productService.search(
                criteria, CatalogPageBuilder.pageable(page, size, sort)));
    }

    @GetMapping("/featured")
    public ResponseEntity<List<ProductSummaryResponse>> featured() {
        return ResponseEntity.ok(productService.listFeatured());
    }

    @GetMapping("/{slug}")
    public ResponseEntity<ProductResponse> detail(@PathVariable String slug) {
        return ResponseEntity.ok(productService.getBySlug(slug));
    }
}
