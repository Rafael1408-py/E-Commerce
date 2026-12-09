package com.portfolio.ecommerce.user.mapper;

import com.portfolio.ecommerce.user.dto.UserResponse;
import com.portfolio.ecommerce.user.entity.User;
import org.springframework.stereotype.Component;

/** Conversor manual entre entidade User e seus DTOs (sem MapStruct/processador de anotações). */
@Component
public class UserMapper {

    public UserResponse toResponse(User user) {
        return new UserResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getRole(),
                user.isEnabled(),
                user.getCreatedAt(),
                user.getUpdatedAt());
    }
}
