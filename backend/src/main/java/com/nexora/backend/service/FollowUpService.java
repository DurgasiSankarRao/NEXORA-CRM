
package com.nexora.backend.service;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import com.nexora.backend.entity.Customer;
import com.nexora.backend.entity.FollowUp;
import com.nexora.backend.entity.FollowUpStatus;
import com.nexora.backend.entity.User;
import com.nexora.backend.repository.CustomerRepository;
import com.nexora.backend.repository.FollowUpRepository;
import com.nexora.backend.repository.UserRepository;

@Service
public class FollowUpService {

    private final FollowUpRepository followUpRepository;
    private final CustomerRepository customerRepository;
    private final UserRepository userRepository;

    public FollowUpService(
            FollowUpRepository followUpRepository,
            CustomerRepository customerRepository,
            UserRepository userRepository) {

        this.followUpRepository = followUpRepository;
        this.customerRepository = customerRepository;
        this.userRepository = userRepository;
    }

    public List<FollowUp> getFollowUpsByCustomer(Long customerId) {

        User currentUser = getAuthenticatedUser();

        if (isSalesExecutive(currentUser)) {
            checkCustomerOwnership(customerId, currentUser);
        }

        return followUpRepository
                .findByCustomerIdOrderByFollowUpDateAsc(customerId)
                .stream()
                .filter(followUp -> canAccessFollowUp(followUp, currentUser))
                .toList();
    }

    public List<FollowUp> getFollowUpsByUser(Long userId) {

        User currentUser = getAuthenticatedUser();

        if (isSalesExecutive(currentUser)
                && !userId.equals(currentUser.getId())) {

            throw new AccessDeniedException(
                    "You cannot view another user's follow-ups");
        }

        Long requestedUserId = isSalesExecutive(currentUser)
                ? currentUser.getId()
                : userId;

        return followUpRepository
                .findByAssignedToIdOrderByFollowUpDateAsc(requestedUserId)
                .stream()
                .filter(followUp -> canAccessFollowUp(followUp, currentUser))
                .toList();
    }

    public List<FollowUp> getFollowUpsByStatus(FollowUpStatus status) {

        User currentUser = getAuthenticatedUser();

        return followUpRepository
                .findByStatusOrderByFollowUpDateAsc(status)
                .stream()
                .filter(followUp -> canAccessFollowUp(followUp, currentUser))
                .toList();
    }

    // Company-wide follow-up statistics
    public Map<String, Object> getFollowUpStatistics() {

        LocalDateTime now = LocalDateTime.now();
        Map<String, Object> statistics = new LinkedHashMap<>();

        long totalFollowUps = followUpRepository.count();

        long pendingFollowUps =
                followUpRepository.countByStatus(FollowUpStatus.PENDING);

        long upcomingFollowUps =
                followUpRepository.countByStatusAndFollowUpDateAfter(
                        FollowUpStatus.PENDING, now);

        long overdueFollowUps =
                followUpRepository.countByStatusAndFollowUpDateBefore(
                        FollowUpStatus.PENDING, now);

        long completedFollowUps =
                followUpRepository.countByStatus(FollowUpStatus.COMPLETED);

        long cancelledFollowUps =
                followUpRepository.countByStatus(FollowUpStatus.CANCELLED);

        statistics.put("totalFollowUps", totalFollowUps);
        statistics.put("pendingFollowUps", pendingFollowUps);
        statistics.put("upcomingFollowUps", upcomingFollowUps);
        statistics.put("overdueFollowUps", overdueFollowUps);
        statistics.put("completedFollowUps", completedFollowUps);
        statistics.put("cancelledFollowUps", cancelledFollowUps);

        return statistics;
    }

    // Employee-specific follow-up statistics
    public Map<String, Object> getFollowUpStatistics(Long userId) {

        LocalDateTime now = LocalDateTime.now();
        Map<String, Object> statistics = new LinkedHashMap<>();

        long totalFollowUps =
                followUpRepository.countByAssignedToId(userId);

        long pendingFollowUps =
                followUpRepository.countByAssignedToIdAndStatus(
                        userId, FollowUpStatus.PENDING);

        long upcomingFollowUps =
                followUpRepository
                        .countByAssignedToIdAndStatusAndFollowUpDateAfter(
                                userId, FollowUpStatus.PENDING, now);

        long overdueFollowUps =
                followUpRepository
                        .countByAssignedToIdAndStatusAndFollowUpDateBefore(
                                userId, FollowUpStatus.PENDING, now);

        long completedFollowUps =
                followUpRepository.countByAssignedToIdAndStatus(
                        userId, FollowUpStatus.COMPLETED);

        long cancelledFollowUps =
                followUpRepository.countByAssignedToIdAndStatus(
                        userId, FollowUpStatus.CANCELLED);

        statistics.put("totalFollowUps", totalFollowUps);
        statistics.put("pendingFollowUps", pendingFollowUps);
        statistics.put("upcomingFollowUps", upcomingFollowUps);
        statistics.put("overdueFollowUps", overdueFollowUps);
        statistics.put("completedFollowUps", completedFollowUps);
        statistics.put("cancelledFollowUps", cancelledFollowUps);

        return statistics;
    }

    public FollowUp createFollowUp(
            Long customerId,
            Long assignedToId,
            LocalDateTime followUpDate,
            String notes) {

        User currentUser = getAuthenticatedUser();

        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() ->
                        new RuntimeException("Customer not found"));

        User assignedTo = userRepository.findById(assignedToId)
                .orElseThrow(() ->
                        new RuntimeException("User not found"));

        if (isSalesExecutive(currentUser)) {

            checkCustomerOwnership(customerId, currentUser);

            if (!assignedTo.getId().equals(currentUser.getId())) {
                throw new AccessDeniedException(
                        "You can assign follow-ups only to yourself");
            }
        }

        FollowUp followUp = new FollowUp();

        followUp.setCustomer(customer);
        followUp.setAssignedTo(assignedTo);
        followUp.setFollowUpDate(followUpDate);
        followUp.setStatus(FollowUpStatus.PENDING);
        followUp.setNotes(notes);

        LocalDateTime now = LocalDateTime.now();

        followUp.setCreatedAt(now);
        followUp.setUpdatedAt(now);

        return followUpRepository.save(followUp);
    }

    public FollowUp completeFollowUp(Long followUpId) {

        FollowUp followUp = getFollowUpAndCheckAccess(followUpId);

        followUp.setStatus(FollowUpStatus.COMPLETED);
        followUp.setUpdatedAt(LocalDateTime.now());

        return followUpRepository.save(followUp);
    }

    public FollowUp cancelFollowUp(Long followUpId) {

        FollowUp followUp = getFollowUpAndCheckAccess(followUpId);

        followUp.setStatus(FollowUpStatus.CANCELLED);
        followUp.setUpdatedAt(LocalDateTime.now());

        return followUpRepository.save(followUp);
    }

    private FollowUp getFollowUpAndCheckAccess(Long followUpId) {

        FollowUp followUp = followUpRepository.findById(followUpId)
                .orElseThrow(() ->
                        new RuntimeException("Follow-up not found"));

        User currentUser = getAuthenticatedUser();

        if (isSalesExecutive(currentUser)) {

            if (followUp.getAssignedTo() == null
                    || !followUp.getAssignedTo().getId()
                            .equals(currentUser.getId())) {

                throw new AccessDeniedException(
                        "You cannot modify another user's follow-up");
            }

            Customer customer = followUp.getCustomer();

            if (customer == null
                    || customer.getAssignedTo() == null
                    || !customer.getAssignedTo().getId()
                            .equals(currentUser.getId())) {

                throw new AccessDeniedException(
                        "You cannot access follow-ups for this customer");
            }
        }

        return followUp;
    }

    private boolean canAccessFollowUp(
            FollowUp followUp, User currentUser) {

        if (!isSalesExecutive(currentUser)) {
            return true;
        }

        return followUp.getAssignedTo() != null
                && followUp.getAssignedTo().getId().equals(currentUser.getId())
                && followUp.getCustomer() != null
                && followUp.getCustomer().getAssignedTo() != null
                && followUp.getCustomer().getAssignedTo().getId()
                        .equals(currentUser.getId());
    }

    private void checkCustomerOwnership(Long customerId, User currentUser) {

        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() ->
                        new RuntimeException("Customer not found"));

        if (customer.getAssignedTo() == null
                || !customer.getAssignedTo().getId()
                        .equals(currentUser.getId())) {

            throw new AccessDeniedException(
                    "You cannot access this customer's follow-ups");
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
                        new AccessDeniedException(
                                "Authenticated user not found"));
    }

    private boolean isSalesExecutive(User user) {

        return user.getRole().getName().name()
                .equals("SALES_EXECUTIVE");
    }
}
