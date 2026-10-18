
package com.nexora.backend.controller;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.nexora.backend.entity.Deal;
import com.nexora.backend.entity.DealStage;

public class DealResponse {

    private Long id;
    private String title;
    private BigDecimal value;
    private DealStage stage;

    private Long customerId;
    private String customerName;

    private Long assignedToId;
    private String assignedToName;

    private String description;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public DealResponse(Deal deal) {

        this.id = deal.getId();
        this.title = deal.getTitle();
        this.value = deal.getValue();
        this.stage = deal.getStage();

        this.customerId = deal.getCustomer().getId();
        this.customerName = deal.getCustomer().getFullName();

        if (deal.getAssignedTo() != null) {
            this.assignedToId = deal.getAssignedTo().getId();
            this.assignedToName = deal.getAssignedTo().getFullName();
        }

        this.description = deal.getDescription();
        this.createdAt = deal.getCreatedAt();
        this.updatedAt = deal.getUpdatedAt();
    }

    public Long getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public BigDecimal getValue() {
        return value;
    }

    public DealStage getStage() {
        return stage;
    }

    public Long getCustomerId() {
        return customerId;
    }

    public String getCustomerName() {
        return customerName;
    }

    public Long getAssignedToId() {
        return assignedToId;
    }

    public String getAssignedToName() {
        return assignedToName;
    }

    public String getDescription() {
        return description;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
