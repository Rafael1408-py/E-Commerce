package com.portfolio.ecommerce.catalog.service;

import com.portfolio.ecommerce.catalog.dto.ProductImageResponse;
import com.portfolio.ecommerce.catalog.dto.ProductRequest;
import com.portfolio.ecommerce.catalog.dto.ProductResponse;
import com.portfolio.ecommerce.catalog.dto.ProductSearchCriteria;
import com.portfolio.ecommerce.catalog.dto.ProductSummaryResponse;
import com.portfolio.ecommerce.catalog.entity.Category;
import com.portfolio.ecommerce.catalog.entity.Product;
import com.portfolio.ecommerce.catalog.entity.ProductImage;
import com.portfolio.ecommerce.catalog.mapper.ProductMapper;
import com.portfolio.ecommerce.catalog.repository.CategoryRepository;
import com.portfolio.ecommerce.catalog.repository.ProductImageRepository;
import com.portfolio.ecommerce.catalog.repository.ProductRepository;
import com.portfolio.ecommerce.catalog.repository.ProductSpecifications;
import com.portfolio.ecommerce.catalog.storage.ImageStorage;
import com.portfolio.ecommerce.common.dto.PageResponse;
import com.portfolio.ecommerce.common.exception.BadRequestException;
import com.portfolio.ecommerce.common.exception.ConflictException;
import com.portfolio.ecommerce.common.exception.ResourceNotFoundException;
import com.portfolio.ecommerce.common.util.SlugUtils;
import com.portfolio.ecommerce.config.CacheConfig;
import com.portfolio.ecommerce.inventory.service.InventoryService;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Regras de produtos e imagens do catálogo. */
@Service
public class ProductService {

    private static final int MAX_ALT_TEXT_LENGTH = 255;

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final ProductImageRepository imageRepository;
    private final ProductMapper productMapper;
    private final ImageStorage imageStorage;
    private final InventoryService inventoryService;

    public ProductService(ProductRepository productRepository,
                          CategoryRepository categoryRepository,
                          ProductImageRepository imageRepository,
                          ProductMapper productMapper,
                          ImageStorage imageStorage,
                          InventoryService inventoryService) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.imageRepository = imageRepository;
        this.productMapper = productMapper;
        this.imageStorage = imageStorage;
        this.inventoryService = inventoryService;
    }

    @Transactional(readOnly = true)
    @Cacheable(cacheNames = CacheConfig.FEATURED_PRODUCTS, key = "'home'")
    public List<ProductSummaryResponse> listFeatured() {
        return productRepository.findTop12ByActiveTrueAndFeaturedTrueOrderByCreatedAtDesc().stream()
                .map(productMapper::toSummary)
                .toList();
    }

    @Transactional(readOnly = true)
    @Cacheable(cacheNames = CacheConfig.PRODUCTS, key = "#slug")
    public ProductResponse getBySlug(String slug) {
        Product product = productRepository.findBySlugAndActiveTrue(slug)
                .orElseThrow(() -> new ResourceNotFoundException("Produto não encontrado"));
        return productMapper.toResponse(product);
    }

    @Transactional(readOnly = true)
    public PageResponse<ProductSummaryResponse> search(ProductSearchCriteria criteria, Pageable pageable) {
        Page<Product> page = productRepository.findAll(ProductSpecifications.filter(criteria), pageable);
        return PageResponse.from(page.map(productMapper::toSummary));
    }

    @Transactional(readOnly = true)
    public ProductResponse getById(UUID id) {
        Product product = productRepository.findWithDetailsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Produto não encontrado"));
        return productMapper.toResponse(product);
    }

    @Transactional
    @CacheEvict(cacheNames = {CacheConfig.PRODUCTS, CacheConfig.FEATURED_PRODUCTS}, allEntries = true)
    public ProductResponse create(ProductRequest request) {
        if (productRepository.existsBySkuIgnoreCase(request.sku().trim())) {
            throw new ConflictException("Já existe um produto com este SKU");
        }
        Category category = findCategory(request.categoryId());
        Instant now = Instant.now();

        Product product = new Product(
                null,
                request.sku().trim(),
                request.name().trim(),
                uniqueSlug(SlugUtils.slugify(request.name())),
                normalizeDescription(request.description()),
                request.price(),
                request.stockOnHand(),
                0,
                category,
                request.active() == null || request.active(),
                Boolean.TRUE.equals(request.featured()),
                now,
                now);
        // Flush garante que a linha do produto exista antes da movimentação de estoque (FK).
        Product saved = productRepository.saveAndFlush(product);
        inventoryService.recordAdjustment(saved.getId(), saved.getStockOnHand());
        return productMapper.toResponse(saved);
    }

    @Transactional
    @CacheEvict(cacheNames = {CacheConfig.PRODUCTS, CacheConfig.FEATURED_PRODUCTS}, allEntries = true)
    public ProductResponse update(UUID id, ProductRequest request) {
        Product product = productRepository.findWithDetailsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Produto não encontrado"));

        String sku = request.sku().trim();
        if (!product.getSku().equalsIgnoreCase(sku) && productRepository.existsBySkuIgnoreCase(sku)) {
            throw new ConflictException("Já existe um produto com este SKU");
        }
        if (request.stockOnHand() < product.getStockReserved()) {
            throw new ConflictException("O estoque não pode ser menor que o estoque reservado");
        }
        int previousStock = product.getStockOnHand();

        product.setSku(sku);
        product.setName(request.name().trim());
        // O slug NÃO é recalculado: ele é a URL pública do produto e precisa permanecer estável.
        product.setDescription(normalizeDescription(request.description()));
        product.setPrice(request.price());
        product.setStockOnHand(request.stockOnHand());
        product.setCategory(findCategory(request.categoryId()));
        if (request.active() != null) {
            product.setActive(request.active());
        }
        if (request.featured() != null) {
            product.setFeatured(request.featured());
        }
        product.setUpdatedAt(Instant.now());
        Product saved = productRepository.save(product);
        inventoryService.recordAdjustment(saved.getId(), request.stockOnHand() - previousStock);
        return productMapper.toResponse(saved);
    }

    @Transactional
    @CacheEvict(cacheNames = {CacheConfig.PRODUCTS, CacheConfig.FEATURED_PRODUCTS}, allEntries = true)
    public void delete(UUID id) {
        Product product = productRepository.findWithDetailsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Produto não encontrado"));
        if (product.getStockReserved() > 0) {
            throw new ConflictException("Produto com estoque reservado não pode ser excluído");
        }
        product.getImages().forEach(image -> imageStorage.delete(image.getStorageKey()));
        productRepository.delete(product);
    }

    @Transactional
    @CacheEvict(cacheNames = {CacheConfig.PRODUCTS, CacheConfig.FEATURED_PRODUCTS}, allEntries = true)
    public ProductImageResponse addImage(UUID productId, MultipartFile file, String altText) {
        Product product = productRepository.findWithDetailsById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Produto não encontrado"));

        ImageStorage.StoredImage stored = imageStorage.store(file);
        ProductImage image = new ProductImage(
                null,
                product,
                stored.storageKey(),
                stored.url(),
                normalizeAltText(altText),
                0,
                Instant.now());
        product.addImage(image);
        product.setUpdatedAt(Instant.now());
        return productMapper.toImageResponse(imageRepository.save(image));
    }

    @Transactional
    @CacheEvict(cacheNames = {CacheConfig.PRODUCTS, CacheConfig.FEATURED_PRODUCTS}, allEntries = true)
    public void removeImage(UUID productId, UUID imageId) {
        Product product = productRepository.findWithDetailsById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Produto não encontrado"));
        ProductImage image = imageRepository.findByIdAndProductId(imageId, productId)
                .orElseThrow(() -> new ResourceNotFoundException("Imagem não encontrada"));

        product.removeImage(image);
        product.setUpdatedAt(Instant.now());
        productRepository.save(product);
        imageStorage.delete(image.getStorageKey());
    }

    private Category findCategory(UUID categoryId) {
        return categoryRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Categoria não encontrada"));
    }

    private String uniqueSlug(String base) {
        String candidate = base;
        int suffix = 2;
        while (productRepository.existsBySlug(candidate)) {
            candidate = base + "-" + suffix++;
        }
        return candidate;
    }

    private static String normalizeDescription(String value) {
        if (value == null) {
            return "";
        }
        return value.trim();
    }

    private static String normalizeAltText(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.length() > MAX_ALT_TEXT_LENGTH) {
            throw new BadRequestException("O texto alternativo deve ter no máximo 255 caracteres");
        }
        return trimmed;
    }
}
