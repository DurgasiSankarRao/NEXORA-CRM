package com.nexora.backend.repository;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.nexora.backend.entity.CustomerInteraction;
import com.nexora.backend.entity.InteractionType;

@Repository
public interface CustomerInteractionRepository
        extends JpaRepository<CustomerInteraction, Long> {

    @EntityGraph(attributePaths = {
            "customer",
            "performedBy",
            "updatedBy"
    })
    Page<CustomerInteraction> findByCustomerIdAndDeletedFalse(
            Long customerId,
            Pageable pageable);

    @EntityGraph(attributePaths = {
            "customer",
            "performedBy",
            "updatedBy"
    })
    Page<CustomerInteraction> findByCustomerIdAndInteractionTypeAndDeletedFalse(
            Long customerId,
            InteractionType interactionType,
            Pageable pageable);

    @EntityGraph(attributePaths = {
            "customer",
            "performedBy",
            "updatedBy"
    })
    Page<CustomerInteraction> findByCustomerIdAndDeletedFalseAndSubjectContainingIgnoreCase(
            Long customerId,
            String subject,
            Pageable pageable);

    @EntityGraph(attributePaths = {
            "customer",
            "performedBy",
            "updatedBy"
    })
    Page<CustomerInteraction> findByCustomerIdAndInteractionTypeAndDeletedFalseAndSubjectContainingIgnoreCase(
            Long customerId,
            InteractionType interactionType,
            String subject,
            Pageable pageable);

    @EntityGraph(attributePaths = {
            "customer",
            "performedBy",
            "updatedBy"
    })
    Optional<CustomerInteraction> findByIdAndCustomerIdAndDeletedFalse(
            Long id,
            Long customerId);

}