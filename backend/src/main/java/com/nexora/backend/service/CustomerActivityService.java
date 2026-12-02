
package com.nexora.backend.service;

import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.nexora.backend.entity.ActivityType;
import com.nexora.backend.entity.Customer;
import com.nexora.backend.entity.CustomerActivity;
import com.nexora.backend.entity.RoleType;
import com.nexora.backend.entity.User;
import com.nexora.backend.exception.ResourceNotFoundException;
import com.nexora.backend.repository.CustomerActivityRepository;
import com.nexora.backend.repository.CustomerRepository;
import com.nexora.backend.repository.UserRepository;

@Service
@Transactional
public class CustomerActivityService {

    private final CustomerActivityRepository customerActivityRepository;
    private final CustomerRepository customerRepository;
    private final UserRepository userRepository;

    public CustomerActivityService(
            CustomerActivityRepository customerActivityRepository,
            CustomerRepository customerRepository,
            UserRepository userRepository) {

        this.customerActivityRepository = customerActivityRepository;
        this.customerRepository = customerRepository;
        this.userRepository = userRepository;
    }

    // GET CUSTOMER ACTIVITY HISTORY

    @Transactional(readOnly = true)
    public List<CustomerActivity> getActivitiesByCustomer(
            Long customerId) {

        User currentUser = getAuthenticatedUser();

        Customer customer = getCustomer(customerId);

        checkCustomerAccess(customer, currentUser);

        return customerActivityRepository
                .findByCustomerIdOrderByCreatedAtDesc(customerId);
    }

    // GET RECENT ACTIVITIES

    @Transactional(readOnly = true)
    public List<CustomerActivity> getRecentActivities() {

        User currentUser = getAuthenticatedUser();

        if (isAdmin(currentUser)) {

            return customerActivityRepository
                    .findTop10ByOrderByCreatedAtDesc();
        }

        if (isSalesManager(currentUser)) {

            return customerActivityRepository
                    .findRecentActivitiesForManager(
                            currentUser.getId(),
                            RoleType.SALES_EXECUTIVE,
                            PageRequest.of(0, 10));
        }

        if (isSalesExecutive(currentUser)) {

            return customerActivityRepository
                    .findTop10ByPerformedByIdAndCustomer_AssignedTo_IdOrderByCreatedAtDesc(
                            currentUser.getId(),
                            currentUser.getId());
        }

        throw new AccessDeniedException(
                "You cannot view customer activities");
    }

    // GET USER-SPECIFIC RECENT ACTIVITIES

    @Transactional(readOnly = true)
    public List<CustomerActivity> getRecentActivitiesByUser(
            Long userId) {

        User currentUser = getAuthenticatedUser();

        if (isAdmin(currentUser)) {

            getUser(userId);

            return customerActivityRepository
                    .findTop10ByPerformedByIdOrderByCreatedAtDesc(userId);
        }

        if (isSalesManager(currentUser)) {

            User targetUser = getUser(userId);

            if (!currentUser.getId().equals(userId)
                    && !isDirectReport(targetUser, currentUser)) {

                throw new AccessDeniedException(
                        "You cannot view this user's activities");
            }

            return customerActivityRepository
                    .findRecentUserActivitiesForManager(
                            currentUser.getId(),
                            userId,
                            RoleType.SALES_EXECUTIVE,
                            PageRequest.of(0, 10));
        }

        if (isSalesExecutive(currentUser)) {

            if (!currentUser.getId().equals(userId)) {

                throw new AccessDeniedException(
                        "You cannot view another user's activities");
            }

            return customerActivityRepository
                    .findTop10ByPerformedByIdAndCustomer_AssignedTo_IdOrderByCreatedAtDesc(
                            currentUser.getId(),
                            currentUser.getId());
        }

        throw new AccessDeniedException(
                "You cannot view customer activities");
    }

    // CREATE CUSTOMER ACTIVITY

    public CustomerActivity createActivity(
            Long customerId,
            Long performedById,
            ActivityType activityType,
            String description) {

        User currentUser = getAuthenticatedUser();

        Customer customer = getCustomer(customerId);

        checkCustomerAccess(customer, currentUser);

        if (activityType == null) {

            throw new IllegalArgumentException(
                    "Activity type is required");
        }

        if (description == null || description.isBlank()) {

            throw new IllegalArgumentException(
                    "Activity description is required");
        }

        String normalizedDescription = description.trim();

        if (normalizedDescription.length() > 500) {

            throw new IllegalArgumentException(
                    "Activity description must not exceed 500 characters");
        }

        // Never trust the performer ID supplied by the client.
        // Always record the authenticated user.

        CustomerActivity activity = new CustomerActivity(
                customer,
                currentUser,
                activityType,
                normalizedDescription
        );

        return customerActivityRepository.save(activity);
    }

    // GET CUSTOMER

    private Customer getCustomer(Long customerId) {

        return customerRepository.findById(customerId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Customer not found"));
    }

    // GET USER

    private User getUser(Long userId) {

        return userRepository.findById(userId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "User not found"));
    }

    // GET AUTHENTICATED USER

    private User getAuthenticatedUser() {

        Authentication authentication =
                SecurityContextHolder.getContext()
                        .getAuthentication();

        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication.getName() == null) {

            throw new AccessDeniedException(
                    "Authentication is required");
        }

        User user = userRepository
                .findByEmail(authentication.getName())
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Authenticated user not found"));

        if (!Boolean.TRUE.equals(user.getActive())) {

            throw new AccessDeniedException(
                    "User account is inactive");
        }

        if (!isAdmin(user)
                && !isSalesManager(user)
                && !isSalesExecutive(user)) {

            throw new AccessDeniedException(
                    "Unsupported user role");
        }

        return user;
    }

    // CUSTOMER ACCESS CONTROL

    private void checkCustomerAccess(
            Customer customer,
            User currentUser) {

        if (isAdmin(currentUser)) {
            return;
        }

        User assignedUser = customer.getAssignedTo();

        if (isSalesManager(currentUser)) {

            if (assignedUser == null
                    || currentUser.getId().equals(assignedUser.getId())
                    || isDirectReport(assignedUser, currentUser)) {

                return;
            }

            throw new AccessDeniedException(
                    "You cannot access activities outside your team");
        }

        if (isSalesExecutive(currentUser)) {

            if (assignedUser != null
                    && currentUser.getId().equals(assignedUser.getId())) {

                return;
            }

            throw new AccessDeniedException(
                    "You cannot access activities for this customer");
        }

        throw new AccessDeniedException(
                "You cannot access customer activities");
    }

    // CHECK DIRECT REPORT

    private boolean isDirectReport(
            User targetUser,
            User manager) {

        return targetUser != null
                && isSalesExecutive(targetUser)
                && targetUser.getManager() != null
                && manager.getId().equals(
                        targetUser.getManager().getId());
    }

    // ROLE HELPERS

    private boolean isAdmin(User user) {

        return user.getRole() != null
                && user.getRole().getName() == RoleType.ADMIN;
    }

    private boolean isSalesManager(User user) {

        return user.getRole() != null
                && user.getRole().getName() == RoleType.SALES_MANAGER;
    }

    private boolean isSalesExecutive(User user) {

        return user.getRole() != null
                && user.getRole().getName() == RoleType.SALES_EXECUTIVE;
    }
}
