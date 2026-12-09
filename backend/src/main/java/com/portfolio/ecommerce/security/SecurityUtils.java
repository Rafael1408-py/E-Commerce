package com.portfolio.ecommerce.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/** Utilitário para obter o id do usuário autenticado (subject do JWT) no contexto de segurança. */
public final class SecurityUtils {

    private SecurityUtils() {
    }

    /** Retorna o subject (id) do usuário autenticado. Lança se não houver autenticação. */
    public static String currentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            throw new IllegalStateException("Usuário não autenticado");
        }
        return auth.getName();
    }
}
