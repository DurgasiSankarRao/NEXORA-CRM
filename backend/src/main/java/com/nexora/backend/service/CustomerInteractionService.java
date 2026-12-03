package com.nexora.backend.service;

import java.time.LocalDateTime;
import java.util.Objects;

import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.nexora.backend.dto.CustomerInteractionRequest;
import com.nexora.backend.entity.Customer;
import com.nexora.backend.entity.CustomerInteraction;
import com.nexora.backend.entity.InteractionType;
import com.nexora.backend.entity.RoleType;
import com.nexora.backend.entity.User;
import com.nexora.backend.exception.ResourceNotFoundException;
import com.nexora.backend.repository.CustomerInteractionRepository;
import com.nexora.backend.repository.CustomerRepository;
import com.nexora.backend.repository.UserRepository;

@Service
@Transactional
public class CustomerInteractionService {

    private final CustomerInteractionRepository interactionRepository;

    private final CustomerRepository customerRepository;

    private final UserRepository userRepository;

    public CustomerInteractionService(
            CustomerInteractionRepository interactionRepository,
            CustomerRepository customerRepository,
            UserRepository userRepository) {

        this.interactionRepository = interactionRepository;
        this.customerRepository = customerRepository;
        this.userRepository = userRepository;
    }

    // =========================================================
    // GET CUSTOMER INTERACTIONS
    // =========================================================

    @Transactional(readOnly = true)
    public Page<CustomerInteraction> getCustomerInteractions(
            Long customerId,
            InteractionType interactionType,
            String search,
            Pageable pageable) {

        User currentUser = getAuthenticatedUser();

        Customer customer = getCustomer(customerId);

        checkCustomerAccess(customer, currentUser);

        boolean hasSearch =
                search != null && !search.isBlank();

        if (interactionType != null && hasSearch) {

            return interactionRepository
                    .findByCustomerIdAndInteractionTypeAndDeletedFalseAndSubjectContainingIgnoreCase(
                            customerId,
                            interactionType,
                            search.strip(),
                            pageable);
        }

        if (interactionType != null) {

            return interactionRepository
                    .findByCustomerIdAndInteractionTypeAndDeletedFalse(
                            customerId,
                            interactionType,
                            pageable);
        }

        if (hasSearch) {

            return interactionRepository
                    .findByCustomerIdAndDeletedFalseAndSubjectContainingIgnoreCase(
                            customerId,
                            search.strip(),
                            pageable);
        }

        return interactionRepository
                .findByCustomerIdAndDeletedFalse(
                        customerId,
                        pageable);
    }

    // =========================================================
    // GET INTERACTION BY ID
    // =========================================================

    @Transactional(readOnly = true)
    public CustomerInteraction getInteractionById(
            Long customerId,
            Long interactionId) {

        User currentUser = getAuthenticatedUser();

        return getAccessibleInteraction(
                customerId,
                interactionId,
                currentUser);
    }

    // =========================================================
    // CREATE INTERACTION
    // =========================================================

    public CustomerInteraction createInteraction(
            Long customerId,
            CustomerInteractionRequest request) {

        User currentUser = getAuthenticatedUser();

        Customer customer = getCustomer(customerId);

        checkCustomerAccess(customer, currentUser);

        validateRequest(request);

        CustomerInteraction interaction =
                new CustomerInteraction();

        interaction.setCustomer(customer);

        interaction.setPerformedBy(currentUser);

        interaction.setDeleted(false);

        applyRequest(interaction, request);

        return interactionRepository.saveAndFlush(interaction);
    }

    // =========================================================
    // UPDATE INTERACTION
    // =========================================================

    public CustomerInteraction updateInteraction(
            Long customerId,
            Long interactionId,
            CustomerInteractionRequest request) {

        User currentUser = getAuthenticatedUser();

        CustomerInteraction interaction =
                getAccessibleInteraction(
                        customerId,
                        interactionId,
                        currentUser);

        validateRequest(request);

        validateVersion(
                interaction,
                request.getVersion());

        applyRequest(interaction, request);

        interaction.setUpdatedBy(currentUser);

        return saveWithVersionCheck(interaction);
    }

    // =========================================================
    // SOFT DELETE INTERACTION
    // =========================================================

    public void deleteInteraction(
            Long customerId,
            Long interactionId,
            Long version) {

        User currentUser = getAuthenticatedUser();

        CustomerInteraction interaction =
                getAccessibleInteraction(
                        customerId,
                        interactionId,
                        currentUser);

        validateVersion(interaction, version);

        interaction.setDeleted(true);

        interaction.setUpdatedBy(currentUser);

        saveWithVersionCheck(interaction);
    }

    // =========================================================
    // APPLY REQUEST DATA
    // =========================================================

    private void applyRequest(
            CustomerInteraction interaction,
            CustomerInteractionRequest request) {

        interaction.setInteractionType(
                request.getInteractionType());

        interaction.setSubject(
                request.getSubject().strip());

        interaction.setDescription(
                request.getDescription().strip());

        String outcome = request.getOutcome();

        interaction.setOutcome(
                outcome == null || outcome.isBlank()
                        ? null
                        : outcome.strip());

        interaction.setInteractionDate(
                request.getInteractionDate());

        interaction.setNextFollowUpAt(
                request.getNextFollowUpAt());
    }

    // =========================================================
    // REQUEST VALIDATION
    // =========================================================

    private void validateRequest(
            CustomerInteractionRequest request) {

        if (request == null) {

            throw new IllegalArgumentException(
                    "Interaction request is required");
        }

        if (request.getInteractionType() == null) {

            throw new IllegalArgumentException(
                    "Interaction type is required");
        }

        if (request.getSubject() == null
                || request.getSubject().isBlank()) {

            throw new IllegalArgumentException(
                    "Subject is required");
        }

        if (request.getSubject().length() > 150) {

            throw new IllegalArgumentException(
                    "Subject must not exceed 150 characters");
        }

        if (request.getDescription() == null
                || request.getDescription().isBlank()) {

            throw new IllegalArgumentException(
                    "Description is required");
        }

        if (request.getDescription().length() > 5000) {

            throw new IllegalArgumentException(
                    "Description must not exceed 5000 characters");
        }

        if (request.getOutcome() != null
                && request.getOutcome().length() > 1000) {

            throw new IllegalArgumentException(
                    "Outcome must not exceed 1000 characters");
        }

        LocalDateTime interactionDate =
                request.getInteractionDate();

        if (interactionDate == null) {

            throw new IllegalArgumentException(
                    "Interaction date is required");
        }

        if (interactionDate.isAfter(LocalDateTime.now())) {

            throw new IllegalArgumentException(
                    "Interaction date cannot be in the future");
        }

        LocalDateTime nextFollowUpAt =
                request.getNextFollowUpAt();

        if (nextFollowUpAt != null
                && nextFollowUpAt.isBefore(interactionDate)) {

            throw new IllegalArgumentException(
                    "Next follow-up date cannot be before the interaction date");
        }
    }

    // =========================================================
    // OPTIMISTIC LOCKING
    // =========================================================

    private void validateVersion(
            CustomerInteraction interaction,
            Long version) {

        if (version == null || version < 0) {

            throw new IllegalArgumentException(
                    "A valid interaction version is required");
        }

        if (!Objects.equals(
                interaction.getVersion(), version)) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Interaction has been modified. Refresh and try again.");
        }
    }

    private CustomerInteraction saveWithVersionCheck(
            CustomerInteraction interaction) {

        try {

            return interactionRepository
                    .saveAndFlush(interaction);

        } catch (OptimisticLockingFailureException ex) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Interaction has been modified by another request. Refresh and try again.",
                    ex);
        }
    }

    // =========================================================
    // CUSTOMER LOOKUP
    // =========================================================

    private Customer getCustomer(Long customerId) {

        return customerRepository.findById(customerId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Customer not found"));
    }

    // =========================================================
    // SECURE INTERACTION LOOKUP
    // =========================================================

    private CustomerInteraction getAccessibleInteraction(
            Long customerId,
            Long interactionId,
            User currentUser) {

        Customer customer = getCustomer(customerId);

        checkCustomerAccess(customer, currentUser);

        return interactionRepository
                .findByIdAndCustomerIdAndDeletedFalse(
                        interactionId,
                        customerId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Interaction not found for this customer"));
    }

    // =========================================================
    // AUTHENTICATED USER VALIDATION
    // =========================================================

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

        User currentUser = userRepository
                .findByEmail(authentication.getName())
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Authenticated user not found"));

        if (!Boolean.TRUE.equals(currentUser.getActive())) {

            throw new AccessDeniedException(
                    "User account is inactive");
        }

        if (currentUser.getRole() == null
                || currentUser.getRole().getName() == null) {

            throw new AccessDeniedException(
                    "User role is not assigned");
        }

        RoleType role = currentUser.getRole().getName();

        if (role != RoleType.ADMIN
                && role != RoleType.SALES_MANAGER
                && role != RoleType.SALES_EXECUTIVE) {

            throw new AccessDeniedException(
                    "Unsupported user role");
        }

        return currentUser;
    }

    // =========================================================
    // CUSTOMER ACCESS CONTROL
    // =========================================================

    private void checkCustomerAccess(
            Customer customer,
            User currentUser) {

        RoleType role = currentUser.getRole().getName();

        User assignedTo = customer.getAssignedTo();

        // ADMIN: Access all customers

        if (role == RoleType.ADMIN) {

            return;
        }

        // SALES MANAGER: Own, team and unassigned customers

        if (role == RoleType.SALES_MANAGER) {

            if (assignedTo == null) {

                return;
            }

            if (Objects.equals(
                    assignedTo.getId(),
                    currentUser.getId())) {

                return;
            }

            if (isDirectTeamMember(
                    assignedTo,
                    currentUser)) {

                return;
            }

            throw new AccessDeniedException(
                    "You cannot access interactions outside your team");
        }

        // SALES EXECUTIVE: Assigned customers only

        if (role == RoleType.SALES_EXECUTIVE) {

            if (assignedTo != null
                    && Objects.equals(
                            assignedTo.getId(),
                            currentUser.getId())) {

                return;
            }

            throw new AccessDeniedException(
                    "You cannot access interactions for this customer");
        }

        throw new AccessDeniedException(
                "Access denied");
    }

    // =========================================================
    // DIRECT TEAM MEMBER VALIDATION
    // =========================================================

    private boolean isDirectTeamMember(
            User assignedTo,
            User manager) {

        return assignedTo.getRole() != null

                && assignedTo.getRole().getName()
                        == RoleType.SALES_EXECUTIVE

                && assignedTo.getManager() != null

                && Objects.equals(
                        assignedTo.getManager().getId(),
                        manager.getId());
    }

}