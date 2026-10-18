
package com.nexora.backend.controller;

import java.math.BigDecimal;
import java.util.List;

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

    @GetMapping
    public List<DealResponse> getAllDeals() {
        return dealService.getAllDeals()
                .stream()
                .map(DealResponse::new)
                .toList();
    }

    @GetMapping("/{dealId}")
    public DealResponse getDealById(@PathVariable Long dealId) {
        return new DealResponse(
                dealService.getDealById(dealId));
    }

    @GetMapping("/customer/{customerId}")
    public List<DealResponse> getDealsByCustomer(
            @PathVariable Long customerId) {

        return dealService.getDealsByCustomer(customerId)
                .stream()
                .map(DealResponse::new)
                .toList();
    }

    @GetMapping("/user/{userId}")
    public List<DealResponse> getDealsByUser(
            @PathVariable Long userId) {

        return dealService.getDealsByUser(userId)
                .stream()
                .map(DealResponse::new)
                .toList();
    }

    @GetMapping("/stage/{stage}")
    public List<DealResponse> getDealsByStage(
            @PathVariable DealStage stage) {

        return dealService.getDealsByStage(stage)
                .stream()
                .map(DealResponse::new)
                .toList();
    }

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

    @PutMapping("/{dealId}/stage")
    public DealResponse updateDealStage(
            @PathVariable Long dealId,
            @RequestParam DealStage stage) {

        Deal deal = dealService.updateDealStage(dealId, stage);

        return new DealResponse(deal);
    }
}
