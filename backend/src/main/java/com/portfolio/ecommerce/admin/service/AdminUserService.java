package com.portfolio.ecommerce.admin.service;

import com.portfolio.ecommerce.admin.dto.AdminUserUpdateRequest;
import com.portfolio.ecommerce.common.dto.PageResponse;
import com.portfolio.ecommerce.common.exception.BadRequestException;
import com.portfolio.ecommerce.common.exception.ConflictException;
import com.portfolio.ecommerce.common.exception.ResourceNotFoundException;
import com.portfolio.ecommerce.user.dto.UserResponse;
import com.portfolio.ecommerce.user.entity.User;
import com.portfolio.ecommerce.user.entity.UserRole;
import com.portfolio.ecommerce.user.mapper.UserMapper;
import com.portfolio.ecommerce.user.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

/** Gestão administrativa de usuários: listagem, consulta e alteração de papel/status. */
@Service
public class AdminUserService {

    private static final int MAX_PAGE_SIZE = 100;

    private final UserRepository userRepository;
    private final UserMapper userMapper;

    public AdminUserService(UserRepository userRepository, UserMapper userMapper) {
        this.userRepository = userRepository;
        this.userMapper = userMapper;
    }

    @Transactional(readOnly = true)
    public PageResponse<UserResponse> list(String q, UserRole role, Boolean enabled, int page, int size) {
        Page<User> users = userRepository.searchForAdmin(
                normalize(q),
                role,
                enabled,
                PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE),
                        Sort.by(Sort.Direction.DESC, "createdAt")));
        return PageResponse.from(users.map(userMapper::toResponse));
    }

    @Transactional(readOnly = true)
    public UserResponse get(UUID id) {
        return userRepository.findById(id)
                .map(userMapper::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado"));
    }

    @Transactional
    public UserResponse update(UUID id, AdminUserUpdateRequest request, UUID currentUserId) {
        if (request.role() == null && request.enabled() == null) {
            throw new BadRequestException("Informe ao menos o papel ou o status do usuário");
        }

        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado"));

        if (id.equals(currentUserId)) {
            if (request.role() != null && request.role() != UserRole.ADMIN) {
                throw new ConflictException("Você não pode remover seu próprio acesso de administrador");
            }
            if (Boolean.FALSE.equals(request.enabled())) {
                throw new ConflictException("Você não pode desativar sua própria conta");
            }
        }

        if (request.role() != null) {
            user.setRole(request.role());
        }
        if (request.enabled() != null) {
            user.setEnabled(request.enabled());
        }
        user.setUpdatedAt(Instant.now());
        return userMapper.toResponse(userRepository.save(user));
    }

    private static String normalize(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
