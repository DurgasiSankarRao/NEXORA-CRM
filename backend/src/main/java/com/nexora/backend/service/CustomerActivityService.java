
package com.nexora.backend.service;

import java.time.LocalDateTime;
import java.util.List;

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

    @Transactional(readOnly = true)
    public List<CustomerActivity> getActivitiesByCustomer(Long customerId) {

        Customer customer = getCustomer(customerId);
        User currentUser = getAuthenticatedUser();

        checkCustomerAccess(customer, currentUser);

        return customerActivityRepository
                .findByCustomerIdOrderByCreatedAtDesc(customerId);
    }

    @Transactional(readOnly = true)
    public List<CustomerActivity> getRecentActivities() {

        User currentUser = getAuthenticatedUser();

        if (isSalesExecutive(currentUser)) {

            return customerActivityRepository
                    .findTop10ByPerformedByIdAndCustomer_AssignedTo_IdOrderByCreatedAtDesc(
                            currentUser.getId(),
                            currentUser.getId());
        }

        return customerActivityRepository
                .findTop10ByOrderByCreatedAtDesc();
    }

    @Transactional(readOnly = true)
    public List<CustomerActivity> getRecentActivitiesByUser(Long userId) {

        User currentUser = getAuthenticatedUser();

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

        return customerActivityRepository
                .findTop10ByPerformedByIdOrderByCreatedAtDesc(userId);
    }

    public CustomerActivity createActivity(
            Long customerId,
            Long performedById,
            ActivityType activityType,
            String description) {

        Customer customer = getCustomer(customerId);
        User currentUser = getAuthenticatedUser();

        checkCustomerAccess(customer, currentUser);

        if (activityType == null) {
            throw new IllegalArgumentException(
                    "Activity type is required");
        }

        if (description == null || description.isBlank()) {
            throw new IllegalArgumentException(
                    "Activity description is required");
        }

        if (description.length() > 5000) {
            throw new IllegalArgumentException(
                    "Activity description must not exceed 5000 characters");
        }

        CustomerActivity activity = new CustomerActivity();

        activity.setCustomer(customer);

        // Always use the authenticated user.
        // Never trust the performedById supplied by the request.
        activity.setPerformedBy(currentUser);

        activity.setActivityType(activityType);
        activity.setDescription(description.trim());
        activity.setCreatedAt(LocalDateTime.now());

        return customerActivityRepository.save(activity);
    }

    private Customer getCustomer(Long customerId) {

        return customerRepository.findById(customerId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Customer not found"));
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

    private void checkCustomerAccess(
            Customer customer,
            User currentUser) {

        if (isSalesExecutive(currentUser)) {

            if (customer.getAssignedTo() == null
                    || !customer.getAssignedTo().getId()
                            .equals(currentUser.getId())) {

                throw new AccessDeniedException(
                        "You cannot access activities for this customer");
            }
        }
    }

    private boolean isSalesExecutive(User user) {

        return user.getRole() != null
                && user.getRole().getName() == RoleType.SALES_EXECUTIVE;
    }
}
