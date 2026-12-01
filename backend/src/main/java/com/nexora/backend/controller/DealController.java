
package com.nexora.backend.controller;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.nexora.backend.entity.Deal;
import com.nexora.backend.entity.DealStage;
import com.nexora.backend.service.DealService;

@RestController
@RequestMapping("/api/deals")
public class DealController {

    private final DealService dealService;

    public DealController(DealService dealService) {
        this.dealService = dealService;
    }

    // GET ALL DEALS
    @GetMapping
    public List<DealResponse> getAllDeals() {
        return dealService.getAllDeals()
                .stream()
                .map(DealResponse::new)
                .toList();
    }

    // GET OVERALL DEAL STATISTICS
    @GetMapping("/statistics")
    public Map<String, Object> getDealStatistics() {
        return dealService.getDealStatistics();
    }

    // GET USER-SPECIFIC DEAL STATISTICS
    @GetMapping("/statistics/user/{userId}")
    public Map<String, Object> getDealStatisticsByUser(
            @PathVariable Long userId) {
        return dealService.getDealStatistics(userId);
    }

    // GET DEAL BY ID
    @GetMapping("/{dealId}")
    public DealResponse getDealById(
            @PathVariable Long dealId) {
        Deal deal = dealService.getDealById(dealId);
        return new DealResponse(deal);
    }

    // GET DEALS BY CUSTOMER
    @GetMapping("/customer/{customerId}")
    public List<DealResponse> getDealsByCustomer(
            @PathVariable Long customerId) {
        return dealService.getDealsByCustomer(customerId)
                .stream()
                .map(DealResponse::new)
                .toList();
    }

    // GET DEALS BY USER
    @GetMapping("/user/{userId}")
    public List<DealResponse> getDealsByUser(
            @PathVariable Long userId) {
        return dealService.getDealsByUser(userId)
                .stream()
                .map(DealResponse::new)
                .toList();
    }

    // GET DEALS BY STAGE
    @GetMapping("/stage/{stage}")
    public List<DealResponse> getDealsByStage(
            @PathVariable DealStage stage) {
        return dealService.getDealsByStage(stage)
                .stream()
                .map(DealResponse::new)
                .toList();
    }

    // CREATE DEAL
    @PostMapping
    public ResponseEntity<DealResponse> createDeal(
            @RequestParam String title,
            @RequestParam BigDecimal value,
            @RequestParam Long customerId,
            @RequestParam(required = false) Long assignedToId,
            @RequestParam(required = false) String description) {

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

    // UPDATE DEAL STAGE
    @PutMapping("/{dealId}/stage")
    public DealResponse updateDealStage(
            @PathVariable Long dealId,
            @RequestParam DealStage stage) {

        Deal updatedDeal = dealService.updateDealStage(
                dealId,
                stage
        );

        return new DealResponse(updatedDeal);
    }
}
