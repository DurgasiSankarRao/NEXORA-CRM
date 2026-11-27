
package com.nexora.backend.controller;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.nexora.backend.entity.Customer;
import com.nexora.backend.entity.FollowUp;
import com.nexora.backend.entity.FollowUpStatus;
import com.nexora.backend.entity.User;
import com.nexora.backend.service.CustomerService;
import com.nexora.backend.service.FollowUpService;
import com.nexora.backend.service.UserService;

@RestController
@RequestMapping("/api/follow-ups")
public class FollowUpController {

    private final FollowUpService followUpService;
    private final UserService userService;
    private final CustomerService customerService;

    public FollowUpController(
            FollowUpService followUpService,
            UserService userService,
            CustomerService customerService) {

        this.followUpService = followUpService;
        this.userService = userService;
        this.customerService = customerService;
    }

    @GetMapping("/customer/{customerId}")
    public List<FollowUpResponse> getFollowUpsByCustomer(
            @PathVariable Long customerId,
            Authentication authentication) {

        User currentUser = getCurrentUser(authentication);

        if (isSalesExecutive(currentUser)) {
            checkCustomerAccess(customerId, currentUser);

            return followUpService.getFollowUpsByCustomer(customerId)
                    .stream()
                    .filter(followUp -> canAccessFollowUp(followUp, currentUser))
                    .map(FollowUpResponse::new)
                    .toList();
        }

        return followUpService.getFollowUpsByCustomer(customerId)
                .stream()
                .map(FollowUpResponse::new)
                .toList();
    }

    @GetMapping("/user/{userId}")
    public List<FollowUpResponse> getFollowUpsByUser(
            @PathVariable Long userId,
            Authentication authentication) {

        User currentUser = getCurrentUser(authentication);

        if (isSalesExecutive(currentUser)
                && !userId.equals(currentUser.getId())) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You cannot view another user's follow-ups"
            );
        }

        Long requestedUserId = isSalesExecutive(currentUser)
                ? currentUser.getId()
                : userId;

        return followUpService.getFollowUpsByUser(requestedUserId)
                .stream()
                .map(FollowUpResponse::new)
                .toList();
    }

    @GetMapping("/status/{status}")
    public List<FollowUpResponse> getFollowUpsByStatus(
            @PathVariable FollowUpStatus status,
            Authentication authentication) {

        User currentUser = getCurrentUser(authentication);

        return followUpService.getFollowUpsByStatus(status)
                .stream()
                .filter(followUp -> canAccessFollowUp(followUp, currentUser))
                .map(FollowUpResponse::new)
                .toList();
    }

    @PostMapping
    public ResponseEntity<FollowUpResponse> createFollowUp(
            @RequestParam Long customerId,
            @RequestParam Long assignedToId,
            @RequestParam LocalDateTime followUpDate,
            @RequestParam String notes,
            Authentication authentication) {

        User currentUser = getCurrentUser(authentication);

        if (isSalesExecutive(currentUser)) {
            checkCustomerAccess(customerId, currentUser);
            assignedToId = currentUser.getId();
        }

        FollowUp followUp = followUpService.createFollowUp(
                customerId,
                assignedToId,
                followUpDate,
                notes
        );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(new FollowUpResponse(followUp));
    }

    @PutMapping("/{followUpId}/complete")
    public ResponseEntity<FollowUpResponse> completeFollowUp(
            @PathVariable Long followUpId,
            Authentication authentication) {

        User currentUser = getCurrentUser(authentication);

        checkFollowUpAccess(followUpId, currentUser);

        FollowUp followUp = followUpService.completeFollowUp(followUpId);

        return ResponseEntity.ok(new FollowUpResponse(followUp));
    }

    @PutMapping("/{followUpId}/cancel")
    public ResponseEntity<FollowUpResponse> cancelFollowUp(
            @PathVariable Long followUpId,
            Authentication authentication) {

        User currentUser = getCurrentUser(authentication);

        checkFollowUpAccess(followUpId, currentUser);

        FollowUp followUp = followUpService.cancelFollowUp(followUpId);

        return ResponseEntity.ok(new FollowUpResponse(followUp));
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

    private boolean canAccessFollowUp(FollowUp followUp, User currentUser) {

        if (!isSalesExecutive(currentUser)) {
            return true;
        }

        return followUp.getAssignedTo() != null
                && followUp.getAssignedTo().getId().equals(currentUser.getId());
    }

    private void checkFollowUpAccess(Long followUpId, User currentUser) {

        if (isSalesExecutive(currentUser)) {

            boolean exists = followUpService.getFollowUpsByUser(currentUser.getId())
                    .stream()
                    .anyMatch(followUp -> followUp.getId().equals(followUpId));

            if (!exists) {
                throw new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Follow-up not found"
                );
            }
        }
    }

    private void checkCustomerAccess(Long customerId, User currentUser) {

        Customer customer = customerService.getCustomerById(customerId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Customer not found"
                ));

        if (customer.getAssignedTo() == null
                || !customer.getAssignedTo().getId().equals(currentUser.getId())) {

            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Customer not found"
            );
        }
    }
}
