
package com.nexora.backend.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.nexora.backend.entity.Deal;
import com.nexora.backend.entity.DealStage;

public interface DealRepository extends JpaRepository<Deal, Long> {

    List<Deal> findByCustomerIdOrderByCreatedAtDesc(Long customerId);

    List<Deal> findByAssignedToIdOrderByCreatedAtDesc(Long userId);

    List<Deal> findByStageOrderByCreatedAtDesc(DealStage stage);
}
