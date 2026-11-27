
package com.nexora.backend.controller;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.nexora.backend.entity.User;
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

        String email = authentication.getName();

        User user = userService.getUserByEmail(email)
                .orElseThrow(() ->
                        new RuntimeException("Authenticated user not found"));

        String role = user.getRole().getName().name();

        Map<String, Object> dashboard = new LinkedHashMap<>();

        if ("SALES_EXECUTIVE".equals(role)) {

            Long userId = user.getId();

            dashboard.put(
                    "customers",
                    customerService.getCustomerStatistics(userId));

            dashboard.put(
                    "deals",
                    dealService.getDealStatistics(userId));

            dashboard.put(
                    "followUps",
                    followUpService.getFollowUpStatistics(userId));

            dashboard.put(
                    "recentActivities",
                    customerActivityService.getRecentActivitiesByUser(userId)
                            .stream()
                            .map(CustomerActivityResponse::new)
                            .toList());

        } else {

            dashboard.put(
                    "customers",
                    customerService.getCustomerStatistics());

            dashboard.put(
                    "deals",
                    dealService.getDealStatistics());

            dashboard.put(
                    "followUps",
                    followUpService.getFollowUpStatistics());

            dashboard.put(
                    "recentActivities",
                    customerActivityService.getRecentActivities()
                            .stream()
                            .map(CustomerActivityResponse::new)
                            .toList());
        }

        return dashboard;
    }
}
