
package com.nexora.backend.service;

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

    // =========================================================
    // GET FOLLOW-UPS BY CUSTOMER
    // =========================================================

    @Transactional(readOnly = true)
    public List<FollowUp> getFollowUpsByCustomer(Long customerId) {

        User currentUser = getAuthenticatedUser();

        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() ->
                        new RuntimeException("Customer not found"));

        checkCustomerAccess(customer, currentUser);

        return followUpRepository
                .findByCustomerIdOrderByFollowUpDateAsc(customerId)
                .stream()
                .filter(followUp ->
                        canAccessFollowUp(followUp, currentUser))
                .peek(this::prepareFollowUpResponse)
                .toList();
    }

    // =========================================================
    // GET FOLLOW-UPS BY USER
    // =========================================================

    @Transactional(readOnly = true)
    public List<FollowUp> getFollowUpsByUser(Long userId) {

        User currentUser = getAuthenticatedUser();

        if (userId == null) {
            throw new IllegalArgumentException("User ID is required");
        }

        if (isSalesExecutive(currentUser)
                && !userId.equals(currentUser.getId())) {

            throw new AccessDeniedException(
                    "You cannot view another user's follow-ups");
        }

        if (isSalesManager(currentUser)) {

            User requestedUser = userRepository.findById(userId)
                    .orElseThrow(() ->
                            new RuntimeException("User not found"));

            boolean isOwnUser =
                    requestedUser.getId().equals(currentUser.getId());

            boolean isOwnTeamExecutive =
                    isSalesExecutive(requestedUser)
                    && requestedUser.getManager() != null
                    && requestedUser.getManager().getId()
                            .equals(currentUser.getId());

            if (!isOwnUser && !isOwnTeamExecutive) {
                throw new AccessDeniedException(
                        "You cannot view follow-ups outside your team");
            }
        }

        return followUpRepository
                .findByAssignedToIdOrderByFollowUpDateAsc(userId)
                .stream()
                .filter(followUp ->
                        canAccessFollowUp(followUp, currentUser))
                .peek(this::prepareFollowUpResponse)
                .toList();
    }

    // =========================================================
    // GET FOLLOW-UPS BY STATUS
    // =========================================================

    @Transactional(readOnly = true)
    public List<FollowUp> getFollowUpsByStatus(FollowUpStatus status) {

        if (status == null) {
            throw new IllegalArgumentException(
                    "Follow-up status is required");
        }

        User currentUser = getAuthenticatedUser();

        return followUpRepository
                .findByStatusOrderByFollowUpDateAsc(status)
                .stream()
                .filter(followUp ->
                        canAccessFollowUp(followUp, currentUser))
                .peek(this::prepareFollowUpResponse)
                .toList();
    }

    // =========================================================
    // ROLE-BASED FOLLOW-UP STATISTICS
    // =========================================================

    @Transactional(readOnly = true)
    public Map<String, Object> getFollowUpStatistics() {

        User currentUser = getAuthenticatedUser();

        List<FollowUp> accessibleFollowUps =
                followUpRepository.findAll()
                        .stream()
                        .filter(followUp ->
                                canAccessFollowUp(
                                        followUp, currentUser))
                        .toList();

        return calculateStatistics(accessibleFollowUps);
    }

    // =========================================================
    // USER-SPECIFIC FOLLOW-UP STATISTICS
    // =========================================================

    @Transactional(readOnly = true)
    public Map<String, Object> getFollowUpStatistics(Long userId) {

        if (userId == null) {
            throw new IllegalArgumentException(
                    "User ID is required");
        }

        User currentUser = getAuthenticatedUser();

        if (isSalesExecutive(currentUser)
                && !userId.equals(currentUser.getId())) {

            throw new AccessDeniedException(
                    "You cannot view another user's statistics");
        }

        if (isSalesManager(currentUser)) {

            User requestedUser = userRepository.findById(userId)
                    .orElseThrow(() ->
                            new RuntimeException("User not found"));

            boolean isOwnUser =
                    requestedUser.getId().equals(currentUser.getId());

            boolean isOwnTeamExecutive =
                    isSalesExecutive(requestedUser)
                    && requestedUser.getManager() != null
                    && requestedUser.getManager().getId()
                            .equals(currentUser.getId());

            if (!isOwnUser && !isOwnTeamExecutive) {
                throw new AccessDeniedException(
                        "You cannot view statistics outside your team");
            }
        }

        List<FollowUp> userFollowUps =
                followUpRepository
                        .findByAssignedToIdOrderByFollowUpDateAsc(userId)
                        .stream()
                        .filter(followUp ->
                                canAccessFollowUp(
                                        followUp, currentUser))
                        .toList();

        return calculateStatistics(userFollowUps);
    }

    // =========================================================
    // CALCULATE FOLLOW-UP STATISTICS
    // =========================================================

    private Map<String, Object> calculateStatistics(
            List<FollowUp> followUps) {

        LocalDateTime now = LocalDateTime.now();

        long totalFollowUps = followUps.size();

        long pendingFollowUps = followUps.stream()
                .filter(followUp ->
                        followUp.getStatus() == FollowUpStatus.PENDING)
                .count();

        long upcomingFollowUps = followUps.stream()
                .filter(followUp ->
                        followUp.getStatus() == FollowUpStatus.PENDING
                        && followUp.getFollowUpDate().isAfter(now))
                .count();

        long overdueFollowUps = followUps.stream()
                .filter(followUp ->
                        followUp.getStatus() == FollowUpStatus.PENDING
                        && followUp.getFollowUpDate().isBefore(now))
                .count();

        long completedFollowUps = followUps.stream()
                .filter(followUp ->
                        followUp.getStatus() == FollowUpStatus.COMPLETED)
                .count();

        long cancelledFollowUps = followUps.stream()
                .filter(followUp ->
                        followUp.getStatus() == FollowUpStatus.CANCELLED)
                .count();

        Map<String, Object> statistics = new LinkedHashMap<>();

        statistics.put("totalFollowUps", totalFollowUps);
        statistics.put("pendingFollowUps", pendingFollowUps);
        statistics.put("upcomingFollowUps", upcomingFollowUps);
        statistics.put("overdueFollowUps", overdueFollowUps);
        statistics.put("completedFollowUps", completedFollowUps);
        statistics.put("cancelledFollowUps", cancelledFollowUps);

        return statistics;
    }

    // =========================================================
    // CREATE FOLLOW-UP
    // =========================================================

    @Transactional
    public FollowUp createFollowUp(
            Long customerId,
            Long assignedToId,
            LocalDateTime followUpDate,
            String notes) {

        if (customerId == null
                || assignedToId == null
                || followUpDate == null) {

            throw new IllegalArgumentException(
                    "Customer, assigned user and follow-up date are required");
        }

        User currentUser = getAuthenticatedUser();

        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() ->
                        new RuntimeException("Customer not found"));

        checkCustomerAccess(customer, currentUser);

        User assignedTo = userRepository.findById(assignedToId)
                .orElseThrow(() ->
                        new RuntimeException("User not found"));

        if (!Boolean.TRUE.equals(assignedTo.getActive())) {
            throw new IllegalArgumentException(
                    "Cannot assign a follow-up to an inactive user");
        }

        if (isSalesExecutive(currentUser)) {

            if (!assignedTo.getId().equals(currentUser.getId())) {
                throw new AccessDeniedException(
                        "You can assign follow-ups only to yourself");
            }

        } else if (isSalesManager(currentUser)) {

            boolean isOwnTeamExecutive =
                    isSalesExecutive(assignedTo)
                    && assignedTo.getManager() != null
                    && assignedTo.getManager().getId()
                            .equals(currentUser.getId());

            if (!isOwnTeamExecutive) {
                throw new AccessDeniedException(
                        "You can assign follow-ups only to active executives in your team");
            }

        } else if (!isAdmin(currentUser)) {

            throw new AccessDeniedException(
                    "You are not authorized to create follow-ups");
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

        FollowUp savedFollowUp = followUpRepository.save(followUp);

        prepareFollowUpResponse(savedFollowUp);

        return savedFollowUp;
    }

    // =========================================================
    // COMPLETE FOLLOW-UP
    // =========================================================

    @Transactional
    public FollowUp completeFollowUp(Long followUpId) {

        FollowUp followUp = getFollowUpAndCheckAccess(followUpId);

        followUp.setStatus(FollowUpStatus.COMPLETED);
        followUp.setUpdatedAt(LocalDateTime.now());

        FollowUp updatedFollowUp = followUpRepository.save(followUp);

        prepareFollowUpResponse(updatedFollowUp);

        return updatedFollowUp;
    }

    // =========================================================
    // CANCEL FOLLOW-UP
    // =========================================================

    @Transactional
    public FollowUp cancelFollowUp(Long followUpId) {

        FollowUp followUp = getFollowUpAndCheckAccess(followUpId);

        followUp.setStatus(FollowUpStatus.CANCELLED);
        followUp.setUpdatedAt(LocalDateTime.now());

        FollowUp updatedFollowUp = followUpRepository.save(followUp);

        prepareFollowUpResponse(updatedFollowUp);

        return updatedFollowUp;
    }

    // =========================================================
    // FIND FOLLOW-UP AND CHECK ACCESS
    // =========================================================

    private FollowUp getFollowUpAndCheckAccess(Long followUpId) {

        FollowUp followUp = followUpRepository.findById(followUpId)
                .orElseThrow(() ->
                        new RuntimeException("Follow-up not found"));

        User currentUser = getAuthenticatedUser();

        if (!canAccessFollowUp(followUp, currentUser)) {
            throw new AccessDeniedException(
                    "You cannot access this follow-up");
        }

        return followUp;
    }

    // =========================================================
    // CHECK FOLLOW-UP ACCESS
    // =========================================================

    private boolean canAccessFollowUp(
            FollowUp followUp,
            User currentUser) {

        if (isAdmin(currentUser)) {
            return true;
        }

        if (followUp.getCustomer() == null
                || followUp.getAssignedTo() == null) {
            return false;
        }

        if (isSalesExecutive(currentUser)) {

            return followUp.getAssignedTo().getId()
                            .equals(currentUser.getId())
                    && followUp.getCustomer().getAssignedTo() != null
                    && followUp.getCustomer().getAssignedTo().getId()
                            .equals(currentUser.getId());
        }

        if (isSalesManager(currentUser)) {

            // Follow-up must be assigned to this manager
            // or one of their own executives.
            if (!belongsToManagerOrOwnTeam(
                    followUp.getAssignedTo(), currentUser)) {
                return false;
            }

            // Unassigned customers are accessible to managers,
            // but only for their own team's follow-ups.
            User customerAssignee =
                    followUp.getCustomer().getAssignedTo();

            if (customerAssignee == null) {
                return true;
            }

            // Assigned customers must belong to this manager
            // or one of their own executives.
            return belongsToManagerOrOwnTeam(
                    customerAssignee, currentUser);
        }

        return false;
    }

    // =========================================================
    // CHECK WHETHER USER BELONGS TO MANAGER OR THEIR TEAM
    // =========================================================

    private boolean belongsToManagerOrOwnTeam(
            User user,
            User manager) {

        if (user == null || manager == null) {
            return false;
        }

        // Manager's own account.
        if (user.getId().equals(manager.getId())) {
            return true;
        }

        // Active or inactive executive reporting directly
        // to this manager. Historical follow-ups remain visible.
        return isSalesExecutive(user)
                && user.getManager() != null
                && user.getManager().getId()
                        .equals(manager.getId());
    }

    // =========================================================
    // CHECK CUSTOMER ACCESS
    // =========================================================

    private void checkCustomerAccess(
            Customer customer,
            User currentUser) {

        if (isAdmin(currentUser)) {
            return;
        }

        User assignedTo = customer.getAssignedTo();

        if (isSalesExecutive(currentUser)) {

            if (assignedTo == null
                    || !assignedTo.getId().equals(currentUser.getId())) {

                throw new AccessDeniedException(
                        "You cannot access this customer's follow-ups");
            }

            return;
        }

        if (isSalesManager(currentUser)) {

            if (assignedTo == null) {
                return;
            }

            boolean belongsToManager =
                    belongsToManagerOrOwnTeam(assignedTo, currentUser);

            if (!belongsToManager) {
                throw new AccessDeniedException(
                        "You cannot access customers outside your team");
            }

            return;
        }

        throw new AccessDeniedException(
                "You are not authorized to access this customer");
    }

    // =========================================================
    // INITIALIZE LAZY RELATIONSHIPS FOR RESPONSE DTO
    // =========================================================

    private void prepareFollowUpResponse(FollowUp followUp) {

        if (followUp.getCustomer() != null) {

            followUp.getCustomer().getId();
            followUp.getCustomer().getFullName();

            if (followUp.getCustomer().getAssignedTo() != null) {
                followUp.getCustomer()
                        .getAssignedTo().getId();
            }
        }

        if (followUp.getAssignedTo() != null) {

            followUp.getAssignedTo().getId();
            followUp.getAssignedTo().getFullName();
        }
    }

    // =========================================================
    // AUTHENTICATED USER
    // =========================================================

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

    // =========================================================
    // ROLE CHECKS
    // =========================================================

    private boolean isAdmin(User user) {

        return user.getRole() != null
                && user.getRole().getName() != null
                && user.getRole().getName().name().equals("ADMIN");
    }

    private boolean isSalesManager(User user) {

        return user.getRole() != null
                && user.getRole().getName() != null
                && user.getRole().getName().name()
                        .equals("SALES_MANAGER");
    }

    private boolean isSalesExecutive(User user) {

        return user.getRole() != null
                && user.getRole().getName() != null
                && user.getRole().getName().name()
                        .equals("SALES_EXECUTIVE");
    }
}
