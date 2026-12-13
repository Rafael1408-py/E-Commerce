package com.portfolio.ecommerce.admin.controller;

import com.portfolio.ecommerce.admin.dto.AdminUserUpdateRequest;
import com.portfolio.ecommerce.admin.service.AdminUserService;
import com.portfolio.ecommerce.common.dto.PageResponse;
import com.portfolio.ecommerce.security.SecurityUtils;
import com.portfolio.ecommerce.user.dto.UserResponse;
import com.portfolio.ecommerce.user.entity.UserRole;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** Gestão de usuários do painel (somente ADMIN). */
@RestController
@RequestMapping("/api/admin/users")
@PreAuthorize("hasRole('ADMIN')")
public class AdminUserController {

    private final AdminUserService adminUserService;

    public AdminUserController(AdminUserService adminUserService) {
        this.adminUserService = adminUserService;
    }

    @GetMapping
    public ResponseEntity<PageResponse<UserResponse>> list(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) UserRole role,
            @RequestParam(required = false) Boolean enabled,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(adminUserService.list(q, role, enabled, page, size));
    }

    @GetMapping("/{id}")
    public ResponseEntity<UserResponse> get(@PathVariable UUID id) {
        return ResponseEntity.ok(adminUserService.get(id));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<UserResponse> update(@PathVariable UUID id,
                                               @Valid @RequestBody AdminUserUpdateRequest request) {
        UUID currentUserId = UUID.fromString(SecurityUtils.currentUserId());
        return ResponseEntity.ok(adminUserService.update(id, request, currentUserId));
    }
}
