package com.portfolio.ecommerce.catalog.controller;

import com.portfolio.ecommerce.catalog.dto.ProductImageResponse;
import com.portfolio.ecommerce.catalog.dto.ProductRequest;
import com.portfolio.ecommerce.catalog.dto.ProductResponse;
import com.portfolio.ecommerce.catalog.dto.ProductSearchCriteria;
import com.portfolio.ecommerce.catalog.dto.ProductSummaryResponse;
import com.portfolio.ecommerce.catalog.service.ProductService;
import com.portfolio.ecommerce.common.dto.PageResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.UUID;

/** Gestão de produtos e imagens (somente ADMIN). */
@RestController
@RequestMapping("/api/admin/products")
@PreAuthorize("hasRole('ADMIN')")
public class AdminProductController {

    private final ProductService productService;

    public AdminProductController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping
    public ResponseEntity<PageResponse<ProductSummaryResponse>> list(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) Boolean active,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "newest") String sort) {

        ProductSearchCriteria criteria = new ProductSearchCriteria(
                q, category, null, null, null, active);
        return ResponseEntity.ok(productService.search(
                criteria, CatalogPageBuilder.pageable(page, size, sort)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ProductResponse> get(@PathVariable UUID id) {
        return ResponseEntity.ok(productService.getById(id));
    }

    @PostMapping
    public ResponseEntity<ProductResponse> create(@Valid @RequestBody ProductRequest request) {
        ProductResponse response = productService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(response.id())
                .toUri();
        return ResponseEntity.created(location).body(response);
    }

    @PutMapping("/{id}")
    public ResponseEntity<ProductResponse> update(@PathVariable UUID id,
                                                  @Valid @RequestBody ProductRequest request) {
        return ResponseEntity.ok(productService.update(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        productService.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping(value = "/{id}/images", consumes = "multipart/form-data")
    public ResponseEntity<ProductImageResponse> addImage(@PathVariable UUID id,
                                                         @RequestParam("file") MultipartFile file,
                                                         @RequestParam(required = false) String altText) {
        ProductImageResponse response = productService.addImage(id, file, altText);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @DeleteMapping("/{id}/images/{imageId}")
    public ResponseEntity<Void> removeImage(@PathVariable UUID id, @PathVariable UUID imageId) {
        productService.removeImage(id, imageId);
        return ResponseEntity.noContent().build();
    }
}
