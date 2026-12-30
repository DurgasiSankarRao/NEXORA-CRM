
package com.nexora.backend.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.nexora.backend.entity.RoleType;
import com.nexora.backend.entity.User;

import jakarta.persistence.LockModeType;

public interface UserRepository extends JpaRepository<User, Long> {

    // Existing authentication and email validation methods.

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    // Fetch users with their role and manager information.

    @Override
    @EntityGraph(attributePaths = {"role", "manager"})
    List<User> findAll();

    @Override
    @EntityGraph(attributePaths = {"role", "manager"})
    Optional<User> findById(Long id);

    // Check duplicate email while excluding the current user.

    boolean existsByEmailAndIdNot(String email, Long id);

    // Count active users belonging to a specific role.

    long countByRole_NameAndActiveTrue(RoleType roleType);

    // Retrieve users assigned to a specific manager.

    @EntityGraph(attributePaths = {"role", "manager"})
    List<User> findByManager_Id(Long managerId);

    // Retrieve active users assigned to a specific manager.

    @EntityGraph(attributePaths = {"role", "manager"})
    List<User> findByManager_IdAndActiveTrue(Long managerId);

    // Check whether a manager has assigned users.

    boolean existsByManager_Id(Long managerId);

    // Check whether a manager has active assigned users.

    boolean existsByManager_IdAndActiveTrue(Long managerId);

    // Retrieve active users belonging to a specific role.

    @EntityGraph(attributePaths = {"role", "manager"})
    List<User> findByRole_NameAndActiveTrue(RoleType roleType);

    // Lock a user during security-sensitive account updates.

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM User u WHERE u.id = :id")
    Optional<User> findByIdForUpdate(@Param("id") Long id);

    // Lock a role's user accounts in a consistent order.
    // Used when protecting administrative account invariants.

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
           SELECT u FROM User u
           WHERE u.role.name = :roleType
           ORDER BY u.id
           """)
    List<User> findAllByRoleForUpdate(
            @Param("roleType") RoleType roleType);

}
