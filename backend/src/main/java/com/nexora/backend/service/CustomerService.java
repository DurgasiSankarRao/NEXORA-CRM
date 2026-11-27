
package com.nexora.backend.service;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.nexora.backend.entity.Customer;
import com.nexora.backend.entity.CustomerStatus;
import com.nexora.backend.entity.RoleType;
import com.nexora.backend.entity.User;
import com.nexora.backend.exception.ResourceNotFoundException;
import com.nexora.backend.repository.CustomerRepository;
import com.nexora.backend.repository.UserRepository;

@Service
@Transactional
public class CustomerService {

    private final CustomerRepository customerRepository;
    private final UserRepository userRepository;

    public CustomerService(
            CustomerRepository customerRepository,
            UserRepository userRepository) {

        this.customerRepository = customerRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<Customer> getAllCustomers() {

        User currentUser = getAuthenticatedUser();

        if (isSalesExecutive(currentUser)) {
            return customerRepository.findByAssignedToId(
                    currentUser.getId());
        }

        return customerRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Optional<Customer> getCustomerById(Long id) {

        Optional<Customer> customer = customerRepository.findById(id);

        if (customer.isEmpty()) {
            return Optional.empty();
        }

        checkCustomerAccess(customer.get(), getAuthenticatedUser());

        return customer;
    }

    @Transactional(readOnly = true)
    public List<Customer> searchCustomers(String search) {

        return filterAccessibleCustomers(
                customerRepository.findByFullNameContainingIgnoreCase(search));
    }

    @Transactional(readOnly = true)
    public List<Customer> searchCustomersByEmail(String email) {

        return filterAccessibleCustomers(
                customerRepository.findByEmailContainingIgnoreCase(email));
    }

    @Transactional(readOnly = true)
    public List<Customer> searchCustomersByPhone(String phone) {

        return filterAccessibleCustomers(
                customerRepository.findByPhoneContaining(phone));
    }

    @Transactional(readOnly = true)
    public List<Customer> searchCustomersByCompany(String company) {

        return filterAccessibleCustomers(
                customerRepository.findByCompanyContainingIgnoreCase(company));
    }

    @Transactional(readOnly = true)
    public List<Customer> searchCustomersBySource(String source) {

        return filterAccessibleCustomers(
                customerRepository.findBySourceContainingIgnoreCase(source));
    }

    @Transactional(readOnly = true)
    public List<Customer> searchCustomersByAddress(String address) {

        return filterAccessibleCustomers(
                customerRepository.findByAddressContainingIgnoreCase(address));
    }

    @Transactional(readOnly = true)
    public List<Customer> searchCustomersByNotes(String notes) {

        return filterAccessibleCustomers(
                customerRepository.findByNotesContainingIgnoreCase(notes));
    }

    @Transactional(readOnly = true)
    public List<Customer> getCustomersByAssignedUser(Long userId) {

        User currentUser = getAuthenticatedUser();

        if (isSalesExecutive(currentUser)
                && !currentUser.getId().equals(userId)) {

            throw new AccessDeniedException(
                    "You cannot view another user's customers");
        }

        return customerRepository.findByAssignedToId(userId);
    }

    @Transactional(readOnly = true)
    public List<Customer> getCustomersByStatus(CustomerStatus status) {

        List<Customer> customers = customerRepository.findByStatus(status);

        return filterAccessibleCustomers(customers);
    }

    @Transactional(readOnly = true)
    public Page<Customer> searchCustomersWithFilters(
            String search,
            String email,
            String phone,
            String company,
            String source,
            String address,
            String notes,
            Long assignedTo,
            CustomerStatus status,
            Pageable pageable) {

        User currentUser = getAuthenticatedUser();

        // Never trust a Sales Executive's requested assignedTo filter.
        if (isSalesExecutive(currentUser)) {
            assignedTo = currentUser.getId();
        }

        return customerRepository.searchCustomersWithFilters(
                search,
                email,
                phone,
                company,
                source,
                address,
                notes,
                assignedTo,
                status,
                pageable
        );
    }

    @Transactional(readOnly = true)
    public long getTotalCustomers() {

        User currentUser = getAuthenticatedUser();

        if (isSalesExecutive(currentUser)) {
            return customerRepository.countByAssignedToId(
                    currentUser.getId());
        }

        return customerRepository.count();
    }

    @Transactional(readOnly = true)
    public long getCustomersByStatusCount(CustomerStatus status) {

        User currentUser = getAuthenticatedUser();

        if (isSalesExecutive(currentUser)) {
            return customerRepository.countByAssignedToIdAndStatus(
                    currentUser.getId(), status);
        }

        return customerRepository.countByStatus(status);
    }

    @Transactional(readOnly = true)
    public long getAssignedCustomersCount() {

        User currentUser = getAuthenticatedUser();

        if (isSalesExecutive(currentUser)) {
            return customerRepository.countByAssignedToId(
                    currentUser.getId());
        }

        return customerRepository.countByAssignedToIsNotNull();
    }

    @Transactional(readOnly = true)
    public long getUnassignedCustomersCount() {

        User currentUser = getAuthenticatedUser();

        if (isSalesExecutive(currentUser)) {
            return 0L;
        }

        return customerRepository.countByAssignedToIsNull();
    }

    // Company-wide statistics for Admin and Sales Manager.
    // Sales Executives receive their own statistics.
    @Transactional(readOnly = true)
    public Map<String, Object> getCustomerStatistics() {

        User currentUser = getAuthenticatedUser();

        if (isSalesExecutive(currentUser)) {
            return getCustomerStatistics(currentUser.getId());
        }

        Map<String, Object> statistics = new LinkedHashMap<>();

        statistics.put("totalCustomers", getTotalCustomers());

        statistics.put(
                "leads",
                getCustomersByStatusCount(CustomerStatus.LEAD));

        statistics.put(
                "prospects",
                getCustomersByStatusCount(CustomerStatus.PROSPECT));

        statistics.put(
                "customers",
                getCustomersByStatusCount(CustomerStatus.CUSTOMER));

        statistics.put(
                "inactive",
                getCustomersByStatusCount(CustomerStatus.INACTIVE));

        statistics.put(
                "assignedCustomers",
                getAssignedCustomersCount());

        statistics.put(
                "unassignedCustomers",
                getUnassignedCustomersCount());

        return statistics;
    }

    // Employee-specific customer statistics.
    @Transactional(readOnly = true)
    public Map<String, Object> getCustomerStatistics(Long userId) {

        User currentUser = getAuthenticatedUser();

        if (isSalesExecutive(currentUser)
                && !currentUser.getId().equals(userId)) {

            throw new AccessDeniedException(
                    "You cannot view another user's customer statistics");
        }

        Map<String, Object> statistics = new LinkedHashMap<>();

        long totalCustomers =
                customerRepository.countByAssignedToId(userId);

        statistics.put("totalCustomers", totalCustomers);

        statistics.put(
                "leads",
                customerRepository.countByAssignedToIdAndStatus(
                        userId, CustomerStatus.LEAD));

        statistics.put(
                "prospects",
                customerRepository.countByAssignedToIdAndStatus(
                        userId, CustomerStatus.PROSPECT));

        statistics.put(
                "customers",
                customerRepository.countByAssignedToIdAndStatus(
                        userId, CustomerStatus.CUSTOMER));

        statistics.put(
                "inactive",
                customerRepository.countByAssignedToIdAndStatus(
                        userId, CustomerStatus.INACTIVE));

        statistics.put("assignedCustomers", totalCustomers);
        statistics.put("unassignedCustomers", 0L);

        return statistics;
    }

    public Customer saveCustomer(Customer customer) {

        if (customer == null) {
            throw new IllegalArgumentException(
                    "Customer details are required");
        }

        User currentUser = getAuthenticatedUser();

        if (isSalesExecutive(currentUser)) {

            // Existing customer updates must belong to this executive.
            if (customer.getId() != null) {

                Customer existingCustomer = customerRepository
                        .findById(customer.getId())
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Customer not found"));

                checkCustomerAccess(existingCustomer, currentUser);
            }

            // A Sales Executive can only assign a customer to themselves.
            customer.setAssignedTo(currentUser);

        } else if (customer.getAssignedTo() != null
                && customer.getAssignedTo().getId() != null) {

            Long userId = customer.getAssignedTo().getId();

            User assignedUser = userRepository.findById(userId)
                    .orElseThrow(() ->
                            new ResourceNotFoundException(
                                    "Assigned user not found"));

            customer.setAssignedTo(assignedUser);
        }

        LocalDateTime now = LocalDateTime.now();

        if (customer.getCreatedAt() == null) {
            customer.setCreatedAt(now);
        }

        customer.setUpdatedAt(now);

        return customerRepository.save(customer);
    }

    public void deleteCustomer(Long id) {

        User currentUser = getAuthenticatedUser();

        if (!isAdmin(currentUser)) {
            throw new AccessDeniedException(
                    "Only an Admin can delete customers");
        }

        Customer customer = customerRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Customer not found"));

        customerRepository.delete(customer);
    }

    private List<Customer> filterAccessibleCustomers(
            List<Customer> customers) {

        User currentUser = getAuthenticatedUser();

        if (!isSalesExecutive(currentUser)) {
            return customers;
        }

        return customers.stream()
                .filter(customer ->
                        customer.getAssignedTo() != null
                        && customer.getAssignedTo().getId()
                                .equals(currentUser.getId()))
                .toList();
    }

    private void checkCustomerAccess(
            Customer customer,
            User currentUser) {

        if (isSalesExecutive(currentUser)) {

            if (customer.getAssignedTo() == null
                    || !customer.getAssignedTo().getId()
                            .equals(currentUser.getId())) {

                throw new AccessDeniedException(
                        "You cannot access this customer");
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

    private boolean isAdmin(User user) {

        return user.getRole() != null
                && user.getRole().getName()
                        == RoleType.ADMIN;
    }
}
