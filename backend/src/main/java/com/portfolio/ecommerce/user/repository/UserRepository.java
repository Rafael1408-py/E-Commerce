package com.portfolio.ecommerce.user.repository;

import com.portfolio.ecommerce.user.entity.User;
import com.portfolio.ecommerce.user.entity.UserRole;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface UserRepository extends JpaRepository<User, UUID> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    /** Busca administrativa por nome/e-mail com filtros opcionais de papel e status. */
    @Query("""
            select u from User u
            where (:q is null
                    or lower(u.name) like lower(concat('%', :q, '%'))
                    or lower(u.email) like lower(concat('%', :q, '%')))
              and (:role is null or u.role = :role)
              and (:enabled is null or u.enabled = :enabled)
            """)
    Page<User> searchForAdmin(@Param("q") String q,
                              @Param("role") UserRole role,
                              @Param("enabled") Boolean enabled,
                              Pageable pageable);
}
