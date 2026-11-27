
package com.nexora.backend.controller;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.nexora.backend.entity.Customer;
import com.nexora.backend.entity.CustomerStatus;
import com.nexora.backend.entity.User;
import com.nexora.backend.service.CustomerService;
import com.nexora.backend.service.UserService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/customers")
public class CustomerController {

    private final CustomerService customerService;
    private final UserService userService;

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "id", "fullName", "email", "phone", "company",
            "status", "source", "address", "notes",
            "createdAt", "updatedAt"
    );

    public CustomerController(
            CustomerService customerService,
            UserService userService) {
        this.customerService = customerService;
        this.userService = userService;
    }

    @GetMapping
    public Page<Customer> getAllCustomers(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String email,
            @RequestParam(required = false) String phone,
            @RequestParam(required = false) String company,
            @RequestParam(required = false) String source,
            @RequestParam(required = false) String address,
            @RequestParam(required = false) String notes,
            @RequestParam(required = false) Long assignedTo,
            @RequestParam(required = false) CustomerStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String direction,
            Authentication authentication) {

        if (page < 0 || size < 1 || size > 100) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Page must be non-negative and size must be between 1 and 100"
            );
        }

        if (!ALLOWED_SORT_FIELDS.contains(sortBy)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid sort field: " + sortBy
            );
        }

        if (!direction.equalsIgnoreCase("asc")
                && !direction.equalsIgnoreCase("desc")) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Direction must be either asc or desc"
            );
        }

        User currentUser = getCurrentUser(authentication);

        if (isSalesExecutive(currentUser)) {
            assignedTo = currentUser.getId();
        }

        Sort sort = direction.equalsIgnoreCase("asc")
                ? Sort.by(sortBy).ascending()
                : Sort.by(sortBy).descending();

        Pageable pageable = PageRequest.of(page, size, sort);

        return customerService.searchCustomersWithFilters(
                search, email, phone, company, source,
                address, notes, assignedTo, status, pageable
        );
    }

    @GetMapping("/stats")
    public Map<String, Object> getCustomerStatistics(
            Authentication authentication) {

        User currentUser = getCurrentUser(authentication);

        if (isSalesExecutive(currentUser)) {
            return customerService.getCustomerStatistics(currentUser.getId());
        }

        Map<String, Object> statistics = new LinkedHashMap<>();

        statistics.put("totalCustomers", customerService.getTotalCustomers());
        statistics.put("leads",
                customerService.getCustomersByStatusCount(CustomerStatus.LEAD));
        statistics.put("prospects",
                customerService.getCustomersByStatusCount(CustomerStatus.PROSPECT));
        statistics.put("customers",
                customerService.getCustomersByStatusCount(CustomerStatus.CUSTOMER));
        statistics.put("inactive",
                customerService.getCustomersByStatusCount(CustomerStatus.INACTIVE));
        statistics.put("assignedCustomers",
                customerService.getAssignedCustomersCount());
        statistics.put("unassignedCustomers",
                customerService.getUnassignedCustomersCount());

        return statistics;
    }

    @GetMapping("/{id}")
    public ResponseEntity<Customer> getCustomerById(
            @PathVariable Long id,
            Authentication authentication) {

        User currentUser = getCurrentUser(authentication);

        return customerService.getCustomerById(id)
                .filter(customer -> canAccessCustomer(customer, currentUser))
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping
    public Customer createCustomer(
            @Valid @RequestBody Customer customer,
            Authentication authentication) {

        User currentUser = getCurrentUser(authentication);

        if (isSalesExecutive(currentUser)) {
            customer.setAssignedTo(currentUser);
        }

        return customerService.saveCustomer(customer);
    }

    @PutMapping("/{id}")
    public ResponseEntity<Customer> updateCustomer(
            @PathVariable Long id,
            @Valid @RequestBody Customer customer,
            Authentication authentication) {

        User currentUser = getCurrentUser(authentication);

        return customerService.getCustomerById(id)
                .filter(existingCustomer ->
                        canAccessCustomer(existingCustomer, currentUser))
                .map(existingCustomer -> {

                    existingCustomer.setFullName(customer.getFullName());
                    existingCustomer.setEmail(customer.getEmail());
                    existingCustomer.setPhone(customer.getPhone());
                    existingCustomer.setCompany(customer.getCompany());
                    existingCustomer.setStatus(customer.getStatus());
                    existingCustomer.setSource(customer.getSource());
                    existingCustomer.setAddress(customer.getAddress());
                    existingCustomer.setNotes(customer.getNotes());

                    if (!isSalesExecutive(currentUser)) {
                        existingCustomer.setAssignedTo(customer.getAssignedTo());
                    }

                    return ResponseEntity.ok(
                            customerService.saveCustomer(existingCustomer)
                    );
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteCustomer(@PathVariable Long id) {

        if (customerService.getCustomerById(id).isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        customerService.deleteCustomer(id);

        return ResponseEntity.noContent().build();
    }

    private User getCurrentUser(Authentication authentication) {
        return userService.getUserByEmail(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Authenticated user not found"
                ));
    }

    private boolean isSalesExecutive(User user) {
        return user.getRole().getName().name().equals("SALES_EXECUTIVE");
    }

    private boolean canAccessCustomer(Customer customer, User currentUser) {

        if (!isSalesExecutive(currentUser)) {
            return true;
        }

        return customer.getAssignedTo() != null
                && customer.getAssignedTo().getId().equals(currentUser.getId());
    }
}
