package com.nexora.backend.controller;

import java.time.LocalDateTime;

import com.nexora.backend.entity.CustomerInteraction;
import com.nexora.backend.entity.InteractionType;

public class CustomerInteractionResponse {

    private final Long id;

    private final Long customerId;

    private final String customerName;

    private final InteractionType interactionType;

    private final String subject;

    private final String description;

    private final String outcome;

    private final LocalDateTime interactionDate;

    private final LocalDateTime nextFollowUpAt;

    private final Long performedById;

    private final String performedByName;

    private final Long updatedById;

    private final String updatedByName;

    private final LocalDateTime createdAt;

    private final LocalDateTime updatedAt;

    private final Long version;

    // =========================================================
    // CONSTRUCTOR
    // =========================================================

    public CustomerInteractionResponse(
            CustomerInteraction interaction) {

        this.id = interaction.getId();

        this.customerId =
                interaction.getCustomer().getId();

        this.customerName =
                interaction.getCustomer().getFullName();

        this.interactionType =
                interaction.getInteractionType();

        this.subject = interaction.getSubject();

        this.description = interaction.getDescription();

        this.outcome = interaction.getOutcome();

        this.interactionDate =
                interaction.getInteractionDate();

        this.nextFollowUpAt =
                interaction.getNextFollowUpAt();

        this.performedById =
                interaction.getPerformedBy().getId();

        this.performedByName =
                interaction.getPerformedBy().getFullName();

        this.updatedById =
                interaction.getUpdatedBy() != null
                        ? interaction.getUpdatedBy().getId()
                        : null;

        this.updatedByName =
                interaction.getUpdatedBy() != null
                        ? interaction.getUpdatedBy().getFullName()
                        : null;

        this.createdAt = interaction.getCreatedAt();

        this.updatedAt = interaction.getUpdatedAt();

        this.version = interaction.getVersion();
    }

    // =========================================================
    // GETTERS
    // =========================================================

    public Long getId() {
        return id;
    }

    public Long getCustomerId() {
        return customerId;
    }

    public String getCustomerName() {
        return customerName;
    }

    public InteractionType getInteractionType() {
        return interactionType;
    }

    public String getSubject() {
        return subject;
    }

    public String getDescription() {
        return description;
    }

    public String getOutcome() {
        return outcome;
    }

    public LocalDateTime getInteractionDate() {
        return interactionDate;
    }

    public LocalDateTime getNextFollowUpAt() {
        return nextFollowUpAt;
    }

    public Long getPerformedById() {
        return performedById;
    }

    public String getPerformedByName() {
        return performedByName;
    }

    public Long getUpdatedById() {
        return updatedById;
    }

    public String getUpdatedByName() {
        return updatedByName;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public Long getVersion() {
        return version;
    }

}