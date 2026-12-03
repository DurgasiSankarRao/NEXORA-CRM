package com.nexora.backend.controller;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.nexora.backend.dto.CustomerInteractionRequest;
import com.nexora.backend.entity.InteractionType;
import com.nexora.backend.service.CustomerInteractionService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/customers/{customerId}/interactions")
public class CustomerInteractionController {

    private final CustomerInteractionService interactionService;

    public CustomerInteractionController(
            CustomerInteractionService interactionService) {

        this.interactionService = interactionService;
    }

    // =========================================================
    // GET ALL CUSTOMER INTERACTIONS
    // =========================================================

    @GetMapping
    public Page<CustomerInteractionResponse> getCustomerInteractions(
            @PathVariable Long customerId,

            @RequestParam(required = false)
            InteractionType interactionType,

            @RequestParam(required = false)
            String search,

            @RequestParam(defaultValue = "0")
            int page,

            @RequestParam(defaultValue = "10")
            int size) {

        if (page < 0 || size < 1 || size > 100) {

            throw new IllegalArgumentException(
                    "Page must be non-negative and size must be between 1 and 100");
        }

        Pageable pageable = PageRequest.of(
                page,
                size,
                Sort.by(
                        Sort.Direction.DESC,
                        "interactionDate",
                        "id"));

        return interactionService
                .getCustomerInteractions(
                        customerId,
                        interactionType,
                        search,
                        pageable)
                .map(CustomerInteractionResponse::new);
    }

    // =========================================================
    // GET INTERACTION BY ID
    // =========================================================

    @GetMapping("/{interactionId}")
    public CustomerInteractionResponse getInteractionById(
            @PathVariable Long customerId,
            @PathVariable Long interactionId) {

        return new CustomerInteractionResponse(
                interactionService.getInteractionById(
                        customerId,
                        interactionId));
    }

    // =========================================================
    // CREATE INTERACTION
    // =========================================================

    @PostMapping
    public ResponseEntity<CustomerInteractionResponse> createInteraction(
            @PathVariable Long customerId,

            @Valid @RequestBody
            CustomerInteractionRequest request) {

        CustomerInteractionResponse response =
                new CustomerInteractionResponse(
                        interactionService.createInteraction(
                                customerId,
                                request));

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    // =========================================================
    // UPDATE INTERACTION
    // =========================================================

    @PutMapping("/{interactionId}")
    public CustomerInteractionResponse updateInteraction(
            @PathVariable Long customerId,
            @PathVariable Long interactionId,

            @Valid @RequestBody
            CustomerInteractionRequest request) {

        return new CustomerInteractionResponse(
                interactionService.updateInteraction(
                        customerId,
                        interactionId,
                        request));
    }

    // =========================================================
    // SOFT DELETE INTERACTION
    // =========================================================

    @DeleteMapping("/{interactionId}")
    public ResponseEntity<Void> deleteInteraction(
            @PathVariable Long customerId,
            @PathVariable Long interactionId,

            @RequestParam(required = false)
            Long version) {

        interactionService.deleteInteraction(
                customerId,
                interactionId,
                version);

        return ResponseEntity.noContent().build();
    }

}