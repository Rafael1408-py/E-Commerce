package com.portfolio.ecommerce.catalog.mapper;

import com.portfolio.ecommerce.catalog.dto.CategoryResponse;
import com.portfolio.ecommerce.catalog.entity.Category;
import org.springframework.stereotype.Component;

/** Conversor manual entre entidade Category e seus DTOs. */
@Component
public class CategoryMapper {

    public CategoryResponse toResponse(Category category) {
        return new CategoryResponse(
                category.getId(),
                category.getName(),
                category.getSlug(),
                category.getDescription(),
                category.isActive());
    }
}
