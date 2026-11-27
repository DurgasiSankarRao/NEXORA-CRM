
package com.nexora.backend.repository;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.nexora.backend.entity.Deal;
import com.nexora.backend.entity.DealStage;

public interface DealRepository extends JpaRepository<Deal, Long> {

    List<Deal> findByCustomerIdOrderByCreatedAtDesc(Long customerId);

    List<Deal> findByAssignedToIdOrderByCreatedAtDesc(Long userId);

    List<Deal> findByStageOrderByCreatedAtDesc(DealStage stage);

    long countByStage(DealStage stage);

    // Employee-specific deal statistics
    long countByAssignedToId(Long userId);

    long countByAssignedToIdAndStage(Long userId, DealStage stage);

    @Query("""
        SELECT COALESCE(SUM(d.value), 0)
        FROM Deal d
        WHERE d.stage NOT IN :stages
        """)
    BigDecimal getActivePipelineValue(
            @Param("stages") List<DealStage> stages
    );

    @Query("""
        SELECT COALESCE(SUM(d.value), 0)
        FROM Deal d
        WHERE d.stage = :stage
        """)
    BigDecimal getTotalValueByStage(
            @Param("stage") DealStage stage
    );

    // Employee-specific pipeline value
    @Query("""
        SELECT COALESCE(SUM(d.value), 0)
        FROM Deal d
        WHERE d.assignedTo.id = :userId
        AND d.stage NOT IN :stages
        """)
    BigDecimal getActivePipelineValueByUser(
            @Param("userId") Long userId,
            @Param("stages") List<DealStage> stages
    );

    // Employee-specific revenue
    @Query("""
        SELECT COALESCE(SUM(d.value), 0)
        FROM Deal d
        WHERE d.assignedTo.id = :userId
        AND d.stage = :stage
        """)
    BigDecimal getTotalValueByUserAndStage(
            @Param("userId") Long userId,
            @Param("stage") DealStage stage
    );

}
