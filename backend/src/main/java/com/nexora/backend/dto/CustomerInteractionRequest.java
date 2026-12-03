package com.nexora.backend.dto;

import java.time.LocalDateTime;

import com.nexora.backend.entity.InteractionType;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public class CustomerInteractionRequest {

    @NotNull(message = "Interaction type is required")
    private InteractionType interactionType;

    @NotBlank(message = "Subject is required")
    @Size(max = 150,
            message = "Subject must not exceed 150 characters")
    private String subject;

    @NotBlank(message = "Description is required")
    @Size(max = 5000,
            message = "Description must not exceed 5000 characters")
    private String description;

    @Size(max = 1000,
            message = "Outcome must not exceed 1000 characters")
    private String outcome;

    @NotNull(message = "Interaction date is required")
    @PastOrPresent(
            message = "Interaction date cannot be in the future")
    private LocalDateTime interactionDate;

    private LocalDateTime nextFollowUpAt;

    @PositiveOrZero(
            message = "Version must be non-negative")
    private Long version;

    // =========================================================
    // CONSTRUCTOR
    // =========================================================

    public CustomerInteractionRequest() {
    }

    // =========================================================
    // GETTERS AND SETTERS
    // =========================================================

    public InteractionType getInteractionType() {
        return interactionType;
    }

    public void setInteractionType(
            InteractionType interactionType) {

        this.interactionType = interactionType;
    }

    public String getSubject() {
        return subject;
    }

    public void setSubject(String subject) {
        this.subject = subject;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getOutcome() {
        return outcome;
    }

    public void setOutcome(String outcome) {
        this.outcome = outcome;
    }

    public LocalDateTime getInteractionDate() {
        return interactionDate;
    }

    public void setInteractionDate(
            LocalDateTime interactionDate) {

        this.interactionDate = interactionDate;
    }

    public LocalDateTime getNextFollowUpAt() {
        return nextFollowUpAt;
    }

    public void setNextFollowUpAt(
            LocalDateTime nextFollowUpAt) {

        this.nextFollowUpAt = nextFollowUpAt;
    }

    public Long getVersion() {
        return version;
    }

    public void setVersion(Long version) {
        this.version = version;
    }

}