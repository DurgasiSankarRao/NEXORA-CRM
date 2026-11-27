
package com.nexora.backend.repository;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.nexora.backend.entity.FollowUp;
import com.nexora.backend.entity.FollowUpStatus;

public interface FollowUpRepository extends JpaRepository<FollowUp, Long> {

    List<FollowUp> findByCustomerIdOrderByFollowUpDateAsc(Long customerId);

    List<FollowUp> findByAssignedToIdOrderByFollowUpDateAsc(Long userId);

    List<FollowUp> findByStatusOrderByFollowUpDateAsc(FollowUpStatus status);

    long countByStatus(FollowUpStatus status);

    long countByStatusAndFollowUpDateAfter(
            FollowUpStatus status,
            LocalDateTime date
    );

    long countByStatusAndFollowUpDateBefore(
            FollowUpStatus status,
            LocalDateTime date
    );

    // Employee-specific follow-up statistics
    long countByAssignedToId(Long userId);

    long countByAssignedToIdAndStatus(
            Long userId,
            FollowUpStatus status
    );

    long countByAssignedToIdAndStatusAndFollowUpDateAfter(
            Long userId,
            FollowUpStatus status,
            LocalDateTime date
    );

    long countByAssignedToIdAndStatusAndFollowUpDateBefore(
            Long userId,
            FollowUpStatus status,
            LocalDateTime date
    );

}
