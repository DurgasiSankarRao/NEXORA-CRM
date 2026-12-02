package com.nexora.backend.repository;

import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.nexora.backend.entity.CustomerActivity;
import com.nexora.backend.entity.RoleType;

public interface CustomerActivityRepository
        extends JpaRepository<CustomerActivity, Long> {

    @EntityGraph(attributePaths = {"customer", "performedBy"})
    List<CustomerActivity> findByCustomerIdOrderByCreatedAtDesc(
            Long customerId);

    @EntityGraph(attributePaths = {"customer", "performedBy"})
    List<CustomerActivity> findTop10ByOrderByCreatedAtDesc();

    @EntityGraph(attributePaths = {"customer", "performedBy"})
    List<CustomerActivity> findTop10ByPerformedByIdOrderByCreatedAtDesc(
            Long userId);

    @EntityGraph(attributePaths = {"customer", "performedBy"})
    List<CustomerActivity>
            findTop10ByPerformedByIdAndCustomer_AssignedTo_IdOrderByCreatedAtDesc(
                    Long userId,
                    Long assignedToId);

    @EntityGraph(attributePaths = {"customer", "performedBy"})
    @Query("""
            SELECT a
            FROM CustomerActivity a
            JOIN a.customer c
            LEFT JOIN c.assignedTo assignee
            LEFT JOIN assignee.role assigneeRole
            LEFT JOIN assignee.manager customerManager
            JOIN a.performedBy performer
            LEFT JOIN performer.role performerRole
            LEFT JOIN performer.manager performerManager
            WHERE
                (
                    assignee IS NULL
                    OR assignee.id = :managerId
                    OR (
                        customerManager.id = :managerId
                        AND assigneeRole.name = :executiveRole
                    )
                )
                AND
                (
                    performer.id = :managerId
                    OR (
                        performerManager.id = :managerId
                        AND performerRole.name = :executiveRole
                    )
                )
            ORDER BY a.createdAt DESC, a.id DESC
            """)
    List<CustomerActivity> findRecentActivitiesForManager(
            @Param("managerId") Long managerId,
            @Param("executiveRole") RoleType executiveRole,
            Pageable pageable);

    @EntityGraph(attributePaths = {"customer", "performedBy"})
    @Query("""
            SELECT a
            FROM CustomerActivity a
            JOIN a.customer c
            LEFT JOIN c.assignedTo assignee
            LEFT JOIN assignee.role assigneeRole
            LEFT JOIN assignee.manager customerManager
            WHERE a.performedBy.id = :userId
                AND
                (
                    assignee IS NULL
                    OR assignee.id = :managerId
                    OR (
                        customerManager.id = :managerId
                        AND assigneeRole.name = :executiveRole
                    )
                )
            ORDER BY a.createdAt DESC, a.id DESC
            """)
    List<CustomerActivity> findRecentUserActivitiesForManager(
            @Param("managerId") Long managerId,
            @Param("userId") Long userId,
            @Param("executiveRole") RoleType executiveRole,
            Pageable pageable);

}