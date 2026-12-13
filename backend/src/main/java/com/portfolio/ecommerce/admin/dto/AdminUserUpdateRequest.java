package com.portfolio.ecommerce.admin.dto;

import com.portfolio.ecommerce.user.entity.UserRole;

/** Alteração administrativa de papel e/ou status de um usuário. */
public record AdminUserUpdateRequest(
        UserRole role,
        Boolean enabled
) {
}
