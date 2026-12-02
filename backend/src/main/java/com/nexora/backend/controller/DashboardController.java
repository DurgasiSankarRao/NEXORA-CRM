package com.nexora.backend.controller;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.nexora.backend.entity.RoleType;
import com.nexora.backend.entity.User;
import com.nexora.backend.exception.ResourceNotFoundException;
import com.nexora.backend.service.CustomerActivityService;
import com.nexora.backend.service.CustomerService;
import com.nexora.backend.service.DealService;
import com.nexora.backend.service.FollowUpService;
import com.nexora.backend.service.UserService;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final CustomerService customerService;
    private final DealService dealService;
    private final FollowUpService followUpService;
    private final CustomerActivityService customerActivityService;
    private final UserService userService;

    public DashboardController(
            CustomerService customerService,
            DealService dealService,
            FollowUpService followUpService,
            CustomerActivityService customerActivityService,
            UserService userService) {

        this.customerService = customerService;
        this.dealService = dealService;
        this.followUpService = followUpService;
        this.customerActivityService = customerActivityService;
        this.userService = userService;
    }

    @GetMapping
    public Map<String, Object> getDashboardStatistics(
            Authentication authentication) {

        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication.getName() == null) {

            throw new AccessDeniedException(
                    "Authentication is required");
        }

        User user = userService
                .getUserByEmail(authentication.getName())
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Authenticated user not found"));

        if (!Boolean.TRUE.equals(user.getActive())) {

            throw new AccessDeniedException(
                    "User account is inactive");
        }

        if (user.getRole() == null
                || user.getRole().getName() == null) {

            throw new AccessDeniedException(
                    "User role is not assigned");
        }

        RoleType role = user.getRole().getName();

        if (role != RoleType.ADMIN
                && role != RoleType.SALES_MANAGER
                && role != RoleType.SALES_EXECUTIVE) {

            throw new AccessDeniedException(
                    "Unsupported user role");
        }

        Map<String, Object> dashboard =
                new LinkedHashMap<>();

        if (role == RoleType.SALES_EXECUTIVE) {

            Long userId = user.getId();

            dashboard.put(
                    "customers",
                    customerService
                            .getCustomerStatistics(userId));

            dashboard.put(
                    "deals",
                    dealService
                            .getDealStatistics(userId));

            dashboard.put(
                    "followUps",
                    followUpService
                            .getFollowUpStatistics(userId));

            dashboard.put(
                    "recentActivities",
                    customerActivityService
                            .getRecentActivitiesByUser(userId)
                            .stream()
                            .map(CustomerActivityResponse::new)
                            .toList());

        } else {

            dashboard.put(
                    "customers",
                    customerService
                            .getCustomerStatistics());

            dashboard.put(
                    "deals",
                    dealService
                            .getDealStatistics());

            dashboard.put(
                    "followUps",
                    followUpService
                            .getFollowUpStatistics());

            dashboard.put(
                    "recentActivities",
                    customerActivityService
                            .getRecentActivities()
                            .stream()
                            .map(CustomerActivityResponse::new)
                            .toList());
        }

        return dashboard;
    }

}