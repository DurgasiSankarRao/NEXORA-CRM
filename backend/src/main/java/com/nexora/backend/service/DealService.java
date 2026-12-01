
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

    // --------------------------------------------------
    // GET ALL DEALS
    // --------------------------------------------------

    @Transactional(readOnly = true)
    public List<Deal> getAllDeals() {

        User currentUser = getAuthenticatedUser();

        return prepareDeals(
                dealRepository.findAll()
                        .stream()
                        .filter(deal -> canAccessDeal(deal, currentUser))
                        .toList()
        );
    }

    // --------------------------------------------------
    // GET DEAL BY ID
    // --------------------------------------------------

    @Transactional(readOnly = true)
    public Deal getDealById(Long dealId) {

        Deal deal = dealRepository.findById(dealId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Deal not found"));

        checkDealAccess(deal, getAuthenticatedUser());

        return prepareDeal(deal);
    }

    // --------------------------------------------------
    // GET DEALS BY CUSTOMER
    // --------------------------------------------------

    @Transactional(readOnly = true)
    public List<Deal> getDealsByCustomer(Long customerId) {

        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Customer not found"));

        User currentUser = getAuthenticatedUser();

        checkCustomerAccess(customer, currentUser);

        return prepareDeals(
                dealRepository.findByCustomerIdOrderByCreatedAtDesc(customerId)
                        .stream()
                        .filter(deal -> canAccessDeal(deal, currentUser))
                        .toList()
        );
    }

    // --------------------------------------------------
    // GET DEALS BY USER
    // --------------------------------------------------

    @Transactional(readOnly = true)
    public List<Deal> getDealsByUser(Long userId) {

        User currentUser = getAuthenticatedUser();

        User requestedUser = userRepository.findById(userId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("User not found"));

        if (!canViewUser(currentUser, requestedUser)) {
            throw new AccessDeniedException(
                    "You cannot view this user's deals");
        }

        return prepareDeals(
                dealRepository.findByAssignedToIdOrderByCreatedAtDesc(userId)
                        .stream()
                        .filter(deal -> canAccessDeal(deal, currentUser))
                        .toList()
        );
    }

    // --------------------------------------------------
    // GET DEALS BY STAGE
    // --------------------------------------------------

    @Transactional(readOnly = true)
    public List<Deal> getDealsByStage(DealStage stage) {

        if (stage == null) {
            throw new IllegalArgumentException(
                    "Deal stage is required");
        }

        User currentUser = getAuthenticatedUser();

        return prepareDeals(
                dealRepository.findByStageOrderByCreatedAtDesc(stage)
                        .stream()
                        .filter(deal -> canAccessDeal(deal, currentUser))
                        .toList()
        );
    }

    // --------------------------------------------------
    // DEAL STATISTICS
    // --------------------------------------------------

    @Transactional(readOnly = true)
    public Map<String, Object> getDealStatistics() {

        User currentUser = getAuthenticatedUser();

        List<Deal> accessibleDeals = dealRepository.findAll()
                .stream()
                .filter(deal -> canAccessDeal(deal, currentUser))
                .toList();

        return buildDealStatistics(accessibleDeals);
    }

    // --------------------------------------------------
    // USER-SPECIFIC DEAL STATISTICS
    // --------------------------------------------------

    @Transactional(readOnly = true)
    public Map<String, Object> getDealStatistics(Long userId) {

        User currentUser = getAuthenticatedUser();

        User requestedUser = userRepository.findById(userId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("User not found"));

        if (!canViewUser(currentUser, requestedUser)) {
            throw new AccessDeniedException(
                    "You cannot view this user's deal statistics");
        }

        List<Deal> accessibleDeals =
                dealRepository.findByAssignedToIdOrderByCreatedAtDesc(userId)
                        .stream()
                        .filter(deal -> canAccessDeal(deal, currentUser))
                        .toList();

        return buildDealStatistics(accessibleDeals);
    }

    private Map<String, Object> buildDealStatistics(List<Deal> deals) {

        Map<String, Object> statistics = new LinkedHashMap<>();

        List<DealStage> closedStages = List.of(
                DealStage.WON,
                DealStage.LOST
        );

        statistics.put("totalDeals", (long) deals.size());

        BigDecimal activePipelineValue = deals.stream()
                .filter(deal -> !closedStages.contains(deal.getStage()))
                .map(Deal::getValue)
                .filter(value -> value != null)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        statistics.put("activePipelineValue", activePipelineValue);

        long wonDeals = deals.stream()
                .filter(deal -> deal.getStage() == DealStage.WON)
                .count();

        long lostDeals = deals.stream()
                .filter(deal -> deal.getStage() == DealStage.LOST)
                .count();

        BigDecimal wonRevenue = deals.stream()
                .filter(deal -> deal.getStage() == DealStage.WON)
                .map(Deal::getValue)
                .filter(value -> value != null)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        statistics.put("wonDeals", wonDeals);
        statistics.put("lostDeals", lostDeals);
        statistics.put("wonRevenue", wonRevenue);

        Map<String, Long> dealsByStage = new LinkedHashMap<>();

        for (DealStage stage : DealStage.values()) {

            long count = deals.stream()
                    .filter(deal -> deal.getStage() == stage)
                    .count();

            dealsByStage.put(stage.name(), count);
        }

        statistics.put("dealsByStage", dealsByStage);

        return statistics;
    }

    // --------------------------------------------------
    // CREATE DEAL
    // --------------------------------------------------

    public Deal createDeal(
            String title,
            BigDecimal value,
            Long customerId,
            Long assignedToId,
            String description) {

        User currentUser = getAuthenticatedUser();

        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException(
                    "Deal title is required");
        }

        if (value == null || value.signum() < 0) {
            throw new IllegalArgumentException(
                    "Deal value must be zero or greater");
        }

        if (customerId == null) {
            throw new IllegalArgumentException(
                    "Customer ID is required");
        }

        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Customer not found"));

        checkCustomerAccess(customer, currentUser);

        User assignedTo = null;

        if (isSalesExecutive(currentUser)) {

            // Sales Executives can assign deals only to themselves.
            assignedTo = currentUser;

        } else if (isSalesManager(currentUser)) {

            // Default an unassigned deal to the manager.
            if (assignedToId == null) {
                assignedTo = currentUser;
            } else {
                assignedTo = userRepository.findById(assignedToId)
                        .orElseThrow(() ->
                                new ResourceNotFoundException("User not found"));
            }

            if (!Boolean.TRUE.equals(assignedTo.getActive())) {
                throw new IllegalArgumentException(
                        "Deals can only be assigned to active users");
            }

            if (!isSelfOrDirectReport(assignedTo, currentUser)) {
                throw new AccessDeniedException(
                        "You can assign deals only to yourself or your direct-report executives");
            }

        } else if (isAdmin(currentUser)) {

            if (assignedToId != null) {
                assignedTo = userRepository.findById(assignedToId)
                        .orElseThrow(() ->
                                new ResourceNotFoundException("User not found"));

                if (!Boolean.TRUE.equals(assignedTo.getActive())) {
                    throw new IllegalArgumentException(
                            "Deals can only be assigned to active users");
                }
            }

        } else {
            throw new AccessDeniedException(
                    "You are not authorized to create deals");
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

        return prepareDeal(dealRepository.save(deal));
    }

    // --------------------------------------------------
    // UPDATE DEAL STAGE
    // --------------------------------------------------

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

        return prepareDeal(dealRepository.save(deal));
    }

    // --------------------------------------------------
    // ACCESS CONTROL
    // --------------------------------------------------

    private boolean canAccessDeal(Deal deal, User currentUser) {

        if (isAdmin(currentUser)) {
            return true;
        }

        if (deal.getAssignedTo() == null) {
            return false;
        }

        if (isSalesExecutive(currentUser)) {

            return deal.getAssignedTo().getId().equals(currentUser.getId())
                    && canAccessCustomer(deal.getCustomer(), currentUser);
        }

        if (isSalesManager(currentUser)) {

            return isSelfOrDirectReport(deal.getAssignedTo(), currentUser)
                    && canAccessCustomer(deal.getCustomer(), currentUser);
        }

        return false;
    }

    private void checkDealAccess(Deal deal, User currentUser) {

        if (!canAccessDeal(deal, currentUser)) {
            throw new AccessDeniedException(
                    "You cannot access this deal");
        }
    }

    private boolean canAccessCustomer(
            Customer customer,
            User currentUser) {

        if (customer == null) {
            return false;
        }

        if (isAdmin(currentUser)) {
            return true;
        }

        User assignedTo = customer.getAssignedTo();

        if (isSalesExecutive(currentUser)) {

            return assignedTo != null
                    && assignedTo.getId().equals(currentUser.getId());
        }

        if (isSalesManager(currentUser)) {

            return assignedTo == null
                    || isSelfOrDirectReport(assignedTo, currentUser);
        }

        return false;
    }

    private void checkCustomerAccess(
            Customer customer,
            User currentUser) {

        if (!canAccessCustomer(customer, currentUser)) {
            throw new AccessDeniedException(
                    "You cannot access deals for this customer");
        }
    }

    // --------------------------------------------------
    // USER ACCESS CONTROL
    // --------------------------------------------------

    private boolean canViewUser(User currentUser, User requestedUser) {

        if (isAdmin(currentUser)) {
            return true;
        }

        if (currentUser.getId().equals(requestedUser.getId())) {
            return true;
        }

        if (isSalesManager(currentUser)) {
            return isDirectReport(requestedUser, currentUser);
        }

        return false;
    }

    private boolean isSelfOrDirectReport(
            User user,
            User manager) {

        return user.getId().equals(manager.getId())
                || isDirectReport(user, manager);
    }

    private boolean isDirectReport(
            User user,
            User manager) {

        return user != null
                && manager != null
                && isSalesExecutive(user)
                && user.getManager() != null
                && user.getManager().getId().equals(manager.getId());
    }

    // --------------------------------------------------
    // ROLE CHECKS
    // --------------------------------------------------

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

    // --------------------------------------------------
    // AUTHENTICATED USER
    // --------------------------------------------------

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

    // --------------------------------------------------
    // LAZY RELATIONSHIP RESPONSE PREPARATION
    // --------------------------------------------------

    private List<Deal> prepareDeals(List<Deal> deals) {

        return deals.stream()
                .map(this::prepareDeal)
                .toList();
    }

    private Deal prepareDeal(Deal deal) {

        // Initialize fields required by DealResponse
        // while the service transaction is active.

        if (deal.getCustomer() != null) {
            deal.getCustomer().getId();
            deal.getCustomer().getFullName();
        }

        if (deal.getAssignedTo() != null) {
            deal.getAssignedTo().getId();
            deal.getAssignedTo().getFullName();
        }

        return deal;
    }
}
