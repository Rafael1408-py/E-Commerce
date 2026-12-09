package com.portfolio.ecommerce.catalog.service;

import com.portfolio.ecommerce.catalog.dto.CategoryRequest;
import com.portfolio.ecommerce.catalog.dto.CategoryResponse;
import com.portfolio.ecommerce.catalog.entity.Category;
import com.portfolio.ecommerce.catalog.mapper.CategoryMapper;
import com.portfolio.ecommerce.catalog.repository.CategoryRepository;
import com.portfolio.ecommerce.catalog.repository.ProductRepository;
import com.portfolio.ecommerce.common.exception.ConflictException;
import com.portfolio.ecommerce.common.exception.ResourceNotFoundException;
import com.portfolio.ecommerce.common.util.SlugUtils;
import com.portfolio.ecommerce.config.CacheConfig;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Regras de categorias do catálogo. */
@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final CategoryMapper categoryMapper;

    public CategoryService(CategoryRepository categoryRepository,
                           ProductRepository productRepository,
                           CategoryMapper categoryMapper) {
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
        this.categoryMapper = categoryMapper;
    }

    @Transactional(readOnly = true)
    @Cacheable(cacheNames = CacheConfig.CATEGORIES, key = "'active'")
    public List<CategoryResponse> listActive() {
        return categoryRepository.findAllByActiveTrueOrderByNameAsc().stream()
                .map(categoryMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> listAll() {
        return categoryRepository.findAllByOrderByNameAsc().stream()
                .map(categoryMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public CategoryResponse getById(UUID id) {
        return categoryRepository.findById(id)
                .map(categoryMapper::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Categoria não encontrada"));
    }

    @Transactional
    @CacheEvict(cacheNames = {CacheConfig.CATEGORIES, CacheConfig.PRODUCTS, CacheConfig.FEATURED_PRODUCTS},
            allEntries = true)
    public CategoryResponse create(CategoryRequest request) {
        String name = request.name().trim();
        if (categoryRepository.existsByNameIgnoreCase(name)) {
            throw new ConflictException("Já existe uma categoria com este nome");
        }

        Instant now = Instant.now();
        Category category = new Category(
                null,
                name,
                uniqueSlug(SlugUtils.slugify(name)),
                normalize(request.description()),
                request.active() == null || request.active(),
                now,
                now);
        return categoryMapper.toResponse(categoryRepository.save(category));
    }

    @Transactional
    @CacheEvict(cacheNames = {CacheConfig.CATEGORIES, CacheConfig.PRODUCTS, CacheConfig.FEATURED_PRODUCTS},
            allEntries = true)
    public CategoryResponse update(UUID id, CategoryRequest request) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Categoria não encontrada"));

        String name = request.name().trim();
        if (!category.getName().equalsIgnoreCase(name) && categoryRepository.existsByNameIgnoreCase(name)) {
            throw new ConflictException("Já existe uma categoria com este nome");
        }

        category.setName(name);
        // O slug também é imutável: é a URL pública usada nos filtros do catálogo.
        category.setDescription(normalize(request.description()));
        if (request.active() != null) {
            category.setActive(request.active());
        }
        category.setUpdatedAt(Instant.now());
        return categoryMapper.toResponse(categoryRepository.save(category));
    }

    @Transactional
    @CacheEvict(cacheNames = {CacheConfig.CATEGORIES, CacheConfig.PRODUCTS, CacheConfig.FEATURED_PRODUCTS},
            allEntries = true)
    public void delete(UUID id) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Categoria não encontrada"));
        if (productRepository.existsByCategoryId(id)) {
            throw new ConflictException("Não é possível excluir uma categoria que possui produtos");
        }
        categoryRepository.delete(category);
    }

    private String uniqueSlug(String base) {
        String candidate = base;
        int suffix = 2;
        while (categoryRepository.existsBySlug(candidate)) {
            candidate = base + "-" + suffix++;
        }
        return candidate;
    }

    private static String normalize(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
