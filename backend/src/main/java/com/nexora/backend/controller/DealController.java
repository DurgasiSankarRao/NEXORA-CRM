
package com.nexora.backend.controller;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.nexora.backend.entity.Customer;
import com.nexora.backend.entity.Deal;
import com.nexora.backend.entity.DealStage;
import com.nexora.backend.entity.User;
import com.nexora.backend.service.CustomerService;
import com.nexora.backend.service.DealService;
import com.nexora.backend.service.UserService;

@RestController
@RequestMapping("/api/deals")
public class DealController {

    private final DealService dealService;
    private final UserService userService;
    private final CustomerService customerService;

    public DealController(
            DealService dealService,
            UserService userService,
            CustomerService customerService) {

        this.dealService = dealService;
        this.userService = userService;
        this.customerService = customerService;
    }

    @GetMapping
    public List<DealResponse> getAllDeals(Authentication authentication) {

        User currentUser = getCurrentUser(authentication);

        List<Deal> deals;

        if (isSalesExecutive(currentUser)) {
            deals = dealService.getDealsByUser(currentUser.getId());
        } else {
            deals = dealService.getAllDeals();
        }

        return deals.stream()
                .map(DealResponse::new)
                .toList();
    }

    @GetMapping("/{dealId}")
    public DealResponse getDealById(
            @PathVariable Long dealId,
            Authentication authentication) {

        User currentUser = getCurrentUser(authentication);

        Deal deal = dealService.getDealById(dealId);

        checkDealAccess(deal, currentUser);

        return new DealResponse(deal);
    }

    @GetMapping("/customer/{customerId}")
    public List<DealResponse> getDealsByCustomer(
            @PathVariable Long customerId,
            Authentication authentication) {

        User currentUser = getCurrentUser(authentication);

        if (isSalesExecutive(currentUser)) {
            checkCustomerAccess(customerId, currentUser);
        }

        return dealService.getDealsByCustomer(customerId)
                .stream()
                .filter(deal -> canAccessDeal(deal, currentUser))
                .map(DealResponse::new)
                .toList();
    }

    @GetMapping("/user/{userId}")
    public List<DealResponse> getDealsByUser(
            @PathVariable Long userId,
            Authentication authentication) {

        User currentUser = getCurrentUser(authentication);

        if (isSalesExecutive(currentUser)
                && !userId.equals(currentUser.getId())) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You cannot view another user's deals"
            );
        }

        return dealService.getDealsByUser(
                isSalesExecutive(currentUser) ? currentUser.getId() : userId
        ).stream()
                .map(DealResponse::new)
                .toList();
    }

    @GetMapping("/stage/{stage}")
    public List<DealResponse> getDealsByStage(
            @PathVariable DealStage stage,
            Authentication authentication) {

        User currentUser = getCurrentUser(authentication);

        return dealService.getDealsByStage(stage)
                .stream()
                .filter(deal -> canAccessDeal(deal, currentUser))
                .map(DealResponse::new)
                .toList();
    }

    @PostMapping
    public ResponseEntity<DealResponse> createDeal(
            @RequestParam String title,
            @RequestParam BigDecimal value,
            @RequestParam Long customerId,
            @RequestParam(required = false) Long assignedToId,
            @RequestParam(required = false) String description,
            Authentication authentication) {

        User currentUser = getCurrentUser(authentication);

        if (isSalesExecutive(currentUser)) {
            checkCustomerAccess(customerId, currentUser);
            assignedToId = currentUser.getId();
        }

        Deal deal = dealService.createDeal(
                title,
                value,
                customerId,
                assignedToId,
                description
        );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(new DealResponse(deal));
    }

    @PutMapping("/{dealId}/stage")
    public DealResponse updateDealStage(
            @PathVariable Long dealId,
            @RequestParam DealStage stage,
            Authentication authentication) {

        User currentUser = getCurrentUser(authentication);

        Deal existingDeal = dealService.getDealById(dealId);

        checkDealAccess(existingDeal, currentUser);

        Deal updatedDeal = dealService.updateDealStage(dealId, stage);

        return new DealResponse(updatedDeal);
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

    private boolean canAccessDeal(Deal deal, User currentUser) {

        if (!isSalesExecutive(currentUser)) {
            return true;
        }

        return deal.getAssignedTo() != null
                && deal.getAssignedTo().getId().equals(currentUser.getId());
    }

    private void checkDealAccess(Deal deal, User currentUser) {

        if (!canAccessDeal(deal, currentUser)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Deal not found"
            );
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
