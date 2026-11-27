
package com.nexora.backend.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.nexora.backend.entity.ActivityType;
import com.nexora.backend.entity.Customer;
import com.nexora.backend.entity.CustomerActivity;
import com.nexora.backend.entity.User;
import com.nexora.backend.service.CustomerActivityService;
import com.nexora.backend.service.CustomerService;
import com.nexora.backend.service.UserService;

@RestController
@RequestMapping("/api/customers")
public class CustomerActivityController {

    private final CustomerActivityService customerActivityService;
    private final CustomerService customerService;
    private final UserService userService;

    public CustomerActivityController(
            CustomerActivityService customerActivityService,
            CustomerService customerService,
            UserService userService) {

        this.customerActivityService = customerActivityService;
        this.customerService = customerService;
        this.userService = userService;
    }

    @GetMapping("/{customerId}/activities")
    public List<CustomerActivityResponse> getCustomerActivities(
            @PathVariable Long customerId,
            Authentication authentication) {

        User currentUser = getCurrentUser(authentication);

        checkCustomerAccess(customerId, currentUser);

        return customerActivityService
                .getActivitiesByCustomer(customerId)
                .stream()
                .map(CustomerActivityResponse::new)
                .toList();
    }

    @PostMapping("/{customerId}/activities")
    public ResponseEntity<CustomerActivityResponse> createCustomerActivity(
            @PathVariable Long customerId,
            @RequestParam(required = false) Long performedById,
            @RequestParam ActivityType activityType,
            @RequestParam String description,
            Authentication authentication) {

        User currentUser = getCurrentUser(authentication);

        checkCustomerAccess(customerId, currentUser);

        CustomerActivity activity =
                customerActivityService.createActivity(
                        customerId,
                        currentUser.getId(),
                        activityType,
                        description
                );

        CustomerActivityResponse response =
                new CustomerActivityResponse(activity);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    private User getCurrentUser(Authentication authentication) {

        return userService.getUserByEmail(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Authenticated user not found"
                ));
    }

    private boolean isSalesExecutive(User user) {

        return user.getRole().getName().name()
                .equals("SALES_EXECUTIVE");
    }

    private void checkCustomerAccess(Long customerId, User currentUser) {

        Customer customer = customerService.getCustomerById(customerId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Customer not found"
                ));

        if (isSalesExecutive(currentUser)
                && (customer.getAssignedTo() == null
                || !customer.getAssignedTo().getId().equals(currentUser.getId()))) {

            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Customer not found"
            );
        }
    }
}
