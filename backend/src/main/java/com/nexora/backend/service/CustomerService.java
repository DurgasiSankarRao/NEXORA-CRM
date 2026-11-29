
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

import com.nexora.backend.dto.CustomerRequest;
import com.nexora.backend.dto.CustomerResponse;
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

    // =========================================================
    // DTO-BASED CUSTOMER API METHODS
    // =========================================================

    @Transactional(readOnly = true)
    public Optional<CustomerResponse> getCustomerResponseById(Long id) {

        return getCustomerById(id).map(this::convertToResponse);
    }

    @Transactional(readOnly = true)
    public Page<CustomerResponse> searchCustomerResponsesWithFilters(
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

        Page<Customer> customers;

        if (isSalesExecutive(currentUser)) {

            assignedTo = currentUser.getId();

            customers = customerRepository.searchCustomersWithFilters(
                    normalizeFilter(search),
                    normalizeFilter(email),
                    normalizeFilter(phone),
                    normalizeFilter(company),
                    normalizeFilter(source),
                    normalizeFilter(address),
                    normalizeFilter(notes),
                    assignedTo,
                    status,
                    pageable
            );

        } else if (isSalesManager(currentUser)) {

            customers = customerRepository.searchTeamCustomersWithFilters(
                    currentUser.getId(),
                    normalizeFilter(search),
                    normalizeFilter(email),
                    normalizeFilter(phone),
                    normalizeFilter(company),
                    normalizeFilter(source),
                    normalizeFilter(address),
                    normalizeFilter(notes),
                    assignedTo,
                    status,
                    pageable
            );

        } else {

            customers = customerRepository.searchCustomersWithFilters(
                    normalizeFilter(search),
                    normalizeFilter(email),
                    normalizeFilter(phone),
                    normalizeFilter(company),
                    normalizeFilter(source),
                    normalizeFilter(address),
                    normalizeFilter(notes),
                    assignedTo,
                    status,
                    pageable
            );
        }

        return customers.map(this::convertToResponse);
    }

    public CustomerResponse createCustomer(CustomerRequest request) {

        if (request == null) {
            throw new IllegalArgumentException(
                    "Customer details are required");
        }

        User currentUser = getAuthenticatedUser();

        Customer customer = new Customer();

        customer.setFullName(request.getFullName());
        customer.setEmail(request.getEmail());
        customer.setPhone(request.getPhone());
        customer.setCompany(request.getCompany());

        customer.setStatus(
                request.getStatus() != null
                        ? request.getStatus()
                        : CustomerStatus.LEAD
        );

        customer.setSource(request.getSource());
        customer.setAddress(request.getAddress());
        customer.setNotes(request.getNotes());

        User assignedUser = resolveAssignment(
                currentUser,
                request.getAssignedToId()
        );

        customer.setAssignedTo(assignedUser);

        LocalDateTime now = LocalDateTime.now();
        customer.setCreatedAt(now);
        customer.setUpdatedAt(now);

        Customer savedCustomer = customerRepository.save(customer);

        return convertToResponse(savedCustomer);
    }

    public CustomerResponse updateCustomer(
            Long id,
            CustomerRequest request) {

        if (request == null) {
            throw new IllegalArgumentException(
                    "Customer details are required");
        }

        User currentUser = getAuthenticatedUser();

        Customer customer = customerRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Customer not found"));

        checkCustomerAccess(customer, currentUser);

        customer.setFullName(request.getFullName());
        customer.setEmail(request.getEmail());
        customer.setPhone(request.getPhone());
        customer.setCompany(request.getCompany());

        if (request.getStatus() != null) {
            customer.setStatus(request.getStatus());
        }

        customer.setSource(request.getSource());
        customer.setAddress(request.getAddress());
        customer.setNotes(request.getNotes());

        User assignedUser = resolveAssignment(
                currentUser,
                request.getAssignedToId()
        );

        customer.setAssignedTo(assignedUser);
        customer.setUpdatedAt(LocalDateTime.now());

        Customer updatedCustomer = customerRepository.save(customer);

        return convertToResponse(updatedCustomer);
    }

    private CustomerResponse convertToResponse(Customer customer) {

        User assignedUser = customer.getAssignedTo();

        Long assignedToId = assignedUser != null
                ? assignedUser.getId()
                : null;

        String assignedToName = assignedUser != null
                ? assignedUser.getFullName()
                : null;

        return new CustomerResponse(
                customer.getId(),
                customer.getFullName(),
                customer.getEmail(),
                customer.getPhone(),
                customer.getCompany(),
                customer.getStatus(),
                customer.getSource(),
                customer.getAddress(),
                customer.getNotes(),
                assignedToId,
                assignedToName,
                customer.getCreatedAt(),
                customer.getUpdatedAt()
        );
    }

    private User resolveAssignment(
            User currentUser,
            Long assignedToId) {

        if (isSalesExecutive(currentUser)) {
            return currentUser;
        }

        if (assignedToId == null) {
            return null;
        }

        User assignedUser = userRepository.findById(assignedToId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Assigned user not found"));

        if (!Boolean.TRUE.equals(assignedUser.getActive())) {
            throw new IllegalArgumentException(
                    "Inactive users cannot receive customer assignments");
        }

        if (assignedUser.getRole() == null
                || assignedUser.getRole().getName() == null) {

            throw new IllegalArgumentException(
                    "Assigned user does not have a valid role");
        }

        RoleType currentRole = currentUser.getRole() != null
                ? currentUser.getRole().getName()
                : null;

        RoleType assignedRole = assignedUser.getRole().getName();

        if (currentRole == RoleType.ADMIN) {

            if (assignedRole != RoleType.SALES_MANAGER
                    && assignedRole != RoleType.SALES_EXECUTIVE) {

                throw new AccessDeniedException(
                        "Admin can assign customers only to active Sales Managers or Sales Executives");
            }

        } else if (currentRole == RoleType.SALES_MANAGER) {

            if (assignedRole != RoleType.SALES_EXECUTIVE) {

                throw new AccessDeniedException(
                        "Sales Managers can assign customers only to Sales Executives");
            }

            if (assignedUser.getManager() == null
                    || !assignedUser.getManager().getId()
                            .equals(currentUser.getId())) {

                throw new AccessDeniedException(
                        "You can assign customers only to your own Sales Executives");
            }

        } else {

            throw new AccessDeniedException(
                    "You do not have permission to assign customers");
        }

        return assignedUser;
    }

    private String normalizeFilter(String value) {

        if (value == null || value.isBlank()) {
            return null;
        }

        return value.trim();
    }

    // =========================================================
    // EXISTING CUSTOMER METHODS - PRESERVED AND SECURED
    // =========================================================

    @Transactional(readOnly = true)
    public List<Customer> getAllCustomers() {

        User currentUser = getAuthenticatedUser();

        if (isSalesExecutive(currentUser)) {
            return customerRepository.findByAssignedToId(
                    currentUser.getId());
        }

        if (isSalesManager(currentUser)) {

            List<Customer> customers = customerRepository
                    .findByAssignedToManagerId(currentUser.getId());

            List<Customer> unassignedCustomers = customerRepository
                    .findByAssignedToIsNull();

            return java.util.stream.Stream.concat(
                    customers.stream(),
                    unassignedCustomers.stream()
            ).distinct().toList();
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

        if (isSalesManager(currentUser)) {

            User targetUser = userRepository.findById(userId)
                    .orElseThrow(() ->
                            new ResourceNotFoundException(
                                    "User not found"));

            if (targetUser.getManager() == null
                    || !targetUser.getManager().getId()
                            .equals(currentUser.getId())) {

                throw new AccessDeniedException(
                        "You cannot view customers outside your team");
            }
        }

        return customerRepository.findByAssignedToId(userId);
    }

    @Transactional(readOnly = true)
    public List<Customer> getCustomersByStatus(CustomerStatus status) {

        return filterAccessibleCustomers(
                customerRepository.findByStatus(status));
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

        if (isSalesExecutive(currentUser)) {

            assignedTo = currentUser.getId();

            return customerRepository.searchCustomersWithFilters(
                    search, email, phone, company, source,
                    address, notes, assignedTo, status, pageable);
        }

        if (isSalesManager(currentUser)) {

            return customerRepository.searchTeamCustomersWithFilters(
                    currentUser.getId(),
                    search, email, phone, company, source,
                    address, notes, assignedTo, status, pageable);
        }

        return customerRepository.searchCustomersWithFilters(
                search, email, phone, company, source,
                address, notes, assignedTo, status, pageable);
    }

    // =========================================================
    // CUSTOMER STATISTICS
    // =========================================================

    @Transactional(readOnly = true)
    public long getTotalCustomers() {

        User currentUser = getAuthenticatedUser();

        if (isSalesExecutive(currentUser)) {
            return customerRepository.countByAssignedToId(
                    currentUser.getId());
        }

        if (isSalesManager(currentUser)) {
            return customerRepository.countByAssignedToManagerId(
                    currentUser.getId())
                    + customerRepository.countByAssignedToIsNull();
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

        if (isSalesManager(currentUser)) {
            return customerRepository.countByAssignedToManagerIdAndStatus(
                    currentUser.getId(), status)
                    + customerRepository.countByAssignedToIsNullAndStatus(status);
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

        if (isSalesManager(currentUser)) {
            return customerRepository.countByAssignedToManagerId(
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

    @Transactional(readOnly = true)
    public Map<String, Object> getCustomerStatistics() {

        User currentUser = getAuthenticatedUser();

        if (isSalesExecutive(currentUser)) {
            return getCustomerStatistics(currentUser.getId());
        }

        Map<String, Object> statistics = new LinkedHashMap<>();

        statistics.put("totalCustomers", getTotalCustomers());

        statistics.put("leads",
                getCustomersByStatusCount(CustomerStatus.LEAD));

        statistics.put("prospects",
                getCustomersByStatusCount(CustomerStatus.PROSPECT));

        statistics.put("customers",
                getCustomersByStatusCount(CustomerStatus.CUSTOMER));

        statistics.put("inactive",
                getCustomersByStatusCount(CustomerStatus.INACTIVE));

        statistics.put("assignedCustomers",
                getAssignedCustomersCount());

        statistics.put("unassignedCustomers",
                getUnassignedCustomersCount());

        return statistics;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getCustomerStatistics(Long userId) {

        User currentUser = getAuthenticatedUser();

        if (isSalesExecutive(currentUser)
                && !currentUser.getId().equals(userId)) {

            throw new AccessDeniedException(
                    "You cannot view another user's customer statistics");
        }

        if (isSalesManager(currentUser)
                && !currentUser.getId().equals(userId)) {

            User targetUser = userRepository.findById(userId)
                    .orElseThrow(() ->
                            new ResourceNotFoundException("User not found"));

            if (targetUser.getManager() == null
                    || !targetUser.getManager().getId()
                            .equals(currentUser.getId())) {

                throw new AccessDeniedException(
                        "You cannot view statistics outside your team");
            }
        }

        Map<String, Object> statistics = new LinkedHashMap<>();

        long totalCustomers =
                customerRepository.countByAssignedToId(userId);

        statistics.put("totalCustomers", totalCustomers);

        statistics.put("leads",
                customerRepository.countByAssignedToIdAndStatus(
                        userId, CustomerStatus.LEAD));

        statistics.put("prospects",
                customerRepository.countByAssignedToIdAndStatus(
                        userId, CustomerStatus.PROSPECT));

        statistics.put("customers",
                customerRepository.countByAssignedToIdAndStatus(
                        userId, CustomerStatus.CUSTOMER));

        statistics.put("inactive",
                customerRepository.countByAssignedToIdAndStatus(
                        userId, CustomerStatus.INACTIVE));

        statistics.put("assignedCustomers", totalCustomers);
        statistics.put("unassignedCustomers", 0L);

        return statistics;
    }

    // =========================================================
    // LEGACY SAVE METHOD - PRESERVED AND SECURED
    // =========================================================


public Customer saveCustomer(Customer customer) {

    if (customer == null) {
        throw new IllegalArgumentException(
                "Customer details are required");
    }

    User currentUser = getAuthenticatedUser();

    // Verify access to an existing customer before updating it.
    if (customer.getId() != null) {

        Customer existingCustomer = customerRepository
                .findById(customer.getId())
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Customer not found"));

        checkCustomerAccess(existingCustomer, currentUser);
    }

    if (isSalesExecutive(currentUser)) {

        customer.setAssignedTo(currentUser);

    } else if (customer.getAssignedTo() != null
            && customer.getAssignedTo().getId() != null) {

        User assignedUser = resolveAssignment(
                currentUser,
                customer.getAssignedTo().getId()
        );

        customer.setAssignedTo(assignedUser);
    }

    LocalDateTime now = LocalDateTime.now();

    if (customer.getCreatedAt() == null) {
        customer.setCreatedAt(now);
    }

    customer.setUpdatedAt(now);

    return customerRepository.save(customer);
}


    // =========================================================
    // CUSTOMER DELETION
    // =========================================================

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

    // =========================================================
    // ACCESS CONTROL
    // =========================================================

    private List<Customer> filterAccessibleCustomers(
            List<Customer> customers) {

        User currentUser = getAuthenticatedUser();

        if (isSalesExecutive(currentUser)) {

            return customers.stream()
                    .filter(customer ->
                            customer.getAssignedTo() != null
                            && customer.getAssignedTo().getId()
                                    .equals(currentUser.getId()))
                    .toList();
        }

        if (isSalesManager(currentUser)) {

            return customers.stream()
                    .filter(customer ->
                            customer.getAssignedTo() == null
                            || (customer.getAssignedTo().getManager() != null
                            && customer.getAssignedTo().getManager().getId()
                                    .equals(currentUser.getId())))
                    .toList();
        }

        return customers;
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

        if (isSalesManager(currentUser)) {

            User assignedUser = customer.getAssignedTo();

            if (assignedUser != null
                    && (assignedUser.getManager() == null
                    || !assignedUser.getManager().getId()
                            .equals(currentUser.getId()))) {

                throw new AccessDeniedException(
                        "You cannot access customers outside your team");
            }
        }
    }

    // =========================================================
    // AUTHENTICATION HELPERS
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
                        new ResourceNotFoundException(
                                "Authenticated user not found"));
    }

    private boolean isSalesExecutive(User user) {

        return user != null
                && user.getRole() != null
                && user.getRole().getName() == RoleType.SALES_EXECUTIVE;
    }

    private boolean isSalesManager(User user) {

        return user != null
                && user.getRole() != null
                && user.getRole().getName() == RoleType.SALES_MANAGER;
    }

    private boolean isAdmin(User user) {

        return user != null
                && user.getRole() != null
                && user.getRole().getName() == RoleType.ADMIN;
    }
}
