
package com.nexora.backend.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.nexora.backend.entity.Customer;
import com.nexora.backend.entity.Deal;
import com.nexora.backend.entity.DealStage;
import com.nexora.backend.entity.RoleType;
import com.nexora.backend.entity.User;
import com.nexora.backend.exception.ResourceNotFoundException;
import com.nexora.backend.repository.CustomerRepository;
import com.nexora.backend.repository.DealRepository;
import com.nexora.backend.repository.UserRepository;

@Service
@Transactional
public class DealService {

    private final DealRepository dealRepository;
    private final CustomerRepository customerRepository;
    private final UserRepository userRepository;

    public DealService(
            DealRepository dealRepository,
            CustomerRepository customerRepository,
            UserRepository userRepository) {

        this.dealRepository = dealRepository;
        this.customerRepository = customerRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<Deal> getAllDeals() {

        User currentUser = getAuthenticatedUser();

        if (isSalesExecutive(currentUser)) {
            return dealRepository
                    .findByAssignedToIdOrderByCreatedAtDesc(
                            currentUser.getId());
        }

        return dealRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Deal getDealById(Long dealId) {

        Deal deal = dealRepository.findById(dealId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Deal not found"));

        checkDealAccess(deal, getAuthenticatedUser());

        return deal;
    }

    @Transactional(readOnly = true)
    public List<Deal> getDealsByCustomer(Long customerId) {

        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Customer not found"));

        checkCustomerAccess(customer, getAuthenticatedUser());

        return dealRepository
                .findByCustomerIdOrderByCreatedAtDesc(customerId);
    }

    @Transactional(readOnly = true)
    public List<Deal> getDealsByUser(Long userId) {

        User currentUser = getAuthenticatedUser();

        if (isSalesExecutive(currentUser)
                && !currentUser.getId().equals(userId)) {

            throw new AccessDeniedException(
                    "You cannot view another user's deals");
        }

        return dealRepository
                .findByAssignedToIdOrderByCreatedAtDesc(userId);
    }

    @Transactional(readOnly = true)
    public List<Deal> getDealsByStage(DealStage stage) {

        if (stage == null) {
            throw new IllegalArgumentException(
                    "Deal stage is required");
        }

        User currentUser = getAuthenticatedUser();

        if (isSalesExecutive(currentUser)) {
            return dealRepository
                    .findByAssignedToIdOrderByCreatedAtDesc(
                            currentUser.getId())
                    .stream()
                    .filter(deal -> deal.getStage() == stage)
                    .toList();
        }

        return dealRepository
                .findByStageOrderByCreatedAtDesc(stage);
    }

    // Company-wide deal statistics for Admin and Sales Manager.
    // Sales Executives receive only their own statistics.
    @Transactional(readOnly = true)
    public Map<String, Object> getDealStatistics() {

        User currentUser = getAuthenticatedUser();

        if (isSalesExecutive(currentUser)) {
            return getDealStatistics(currentUser.getId());
        }

        Map<String, Object> statistics = new LinkedHashMap<>();

        List<DealStage> closedStages = List.of(
                DealStage.WON,
                DealStage.LOST
        );

        statistics.put("totalDeals", dealRepository.count());

        statistics.put(
                "activePipelineValue",
                dealRepository.getActivePipelineValue(closedStages)
        );

        statistics.put(
                "wonDeals",
                dealRepository.countByStage(DealStage.WON)
        );

        statistics.put(
                "lostDeals",
                dealRepository.countByStage(DealStage.LOST)
        );

        statistics.put(
                "wonRevenue",
                dealRepository.getTotalValueByStage(DealStage.WON)
        );

        Map<String, Long> dealsByStage = new LinkedHashMap<>();

        for (DealStage stage : DealStage.values()) {
            dealsByStage.put(
                    stage.name(),
                    dealRepository.countByStage(stage)
            );
        }

        statistics.put("dealsByStage", dealsByStage);

        return statistics;
    }

    // Employee-specific deal statistics.
    @Transactional(readOnly = true)
    public Map<String, Object> getDealStatistics(Long userId) {

        User currentUser = getAuthenticatedUser();

        if (isSalesExecutive(currentUser)
                && !currentUser.getId().equals(userId)) {

            throw new AccessDeniedException(
                    "You cannot view another user's deal statistics");
        }

        Map<String, Object> statistics = new LinkedHashMap<>();

        List<DealStage> closedStages = List.of(
                DealStage.WON,
                DealStage.LOST
        );

        statistics.put(
                "totalDeals",
                dealRepository.countByAssignedToId(userId)
        );

        statistics.put(
                "activePipelineValue",
                dealRepository.getActivePipelineValueByUser(
                        userId, closedStages)
        );

        statistics.put(
                "wonDeals",
                dealRepository.countByAssignedToIdAndStage(
                        userId, DealStage.WON)
        );

        statistics.put(
                "lostDeals",
                dealRepository.countByAssignedToIdAndStage(
                        userId, DealStage.LOST)
        );

        statistics.put(
                "wonRevenue",
                dealRepository.getTotalValueByUserAndStage(
                        userId, DealStage.WON)
        );

        Map<String, Long> dealsByStage = new LinkedHashMap<>();

        for (DealStage stage : DealStage.values()) {
            dealsByStage.put(
                    stage.name(),
                    dealRepository.countByAssignedToIdAndStage(
                            userId, stage)
            );
        }

        statistics.put("dealsByStage", dealsByStage);

        return statistics;
    }

    public Deal createDeal(
            String title,
            BigDecimal value,
            Long customerId,
            Long assignedToId,
            String description) {

        User currentUser = getAuthenticatedUser();

        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Customer not found"));

        checkCustomerAccess(customer, currentUser);

        User assignedTo = null;

        if (isSalesExecutive(currentUser)) {

            // A Sales Executive can assign a deal only to themselves.
            assignedTo = currentUser;

        } else if (assignedToId != null) {

            assignedTo = userRepository.findById(assignedToId)
                    .orElseThrow(() ->
                            new ResourceNotFoundException("User not found"));
        }

        LocalDateTime now = LocalDateTime.now();

        Deal deal = new Deal();

        deal.setTitle(title);
        deal.setValue(value);
        deal.setStage(DealStage.LEAD);
        deal.setCustomer(customer);
        deal.setAssignedTo(assignedTo);
        deal.setDescription(description);
        deal.setCreatedAt(now);
        deal.setUpdatedAt(now);

        return dealRepository.save(deal);
    }

    public Deal updateDealStage(Long dealId, DealStage stage) {

        if (stage == null) {
            throw new IllegalArgumentException(
                    "Deal stage is required");
        }

        Deal deal = dealRepository.findById(dealId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Deal not found"));

        checkDealAccess(deal, getAuthenticatedUser());

        deal.setStage(stage);
        deal.setUpdatedAt(LocalDateTime.now());

        return dealRepository.save(deal);
    }

    private void checkDealAccess(Deal deal, User currentUser) {

        if (isSalesExecutive(currentUser)) {

            if (deal.getAssignedTo() == null
                    || !deal.getAssignedTo().getId()
                            .equals(currentUser.getId())) {

                throw new AccessDeniedException(
                        "You cannot access this deal");
            }

            checkCustomerAccess(deal.getCustomer(), currentUser);
        }
    }

    private void checkCustomerAccess(
            Customer customer,
            User currentUser) {

        if (isSalesExecutive(currentUser)) {

            if (customer == null
                    || customer.getAssignedTo() == null
                    || !customer.getAssignedTo().getId()
                            .equals(currentUser.getId())) {

                throw new AccessDeniedException(
                        "You cannot access deals for this customer");
            }
        }
    }

    private User getAuthenticatedUser() {

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication.getName() == null) {

            throw new AccessDeniedException(
                    "Authentication is required");
        }

        return userRepository.findByEmail(authentication.getName())
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Authenticated user not found"));
    }

    private boolean isSalesExecutive(User user) {

        return user.getRole() != null
                && user.getRole().getName()
                        == RoleType.SALES_EXECUTIVE;
    }
}
