package com.workflowx.auth;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserAccountRepository extends JpaRepository<UserAccount, Long> {
    boolean existsByEmailIgnoreCase(String email);

    @EntityGraph(attributePaths = {"roles", "employee"})
    Optional<UserAccount> findByEmailIgnoreCase(String email);

    @EntityGraph(attributePaths = {"roles", "employee"})
    Optional<UserAccount> findByEmployee_Id(Long employeeId);

    long countByRoles_Name(RoleName roleName);
}
