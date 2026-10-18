
package com.nexora.backend.controller;

import java.time.LocalDateTime;

import com.nexora.backend.entity.Note;

public class NoteResponse {

    private final Long id;
    private final Long customerId;
    private final String customerName;
    private final String content;
    private final Long createdById;
    private final String createdByName;
    private final Long updatedById;
    private final String updatedByName;
    private final LocalDateTime createdAt;
    private final LocalDateTime updatedAt;
    private final Long version;

    public NoteResponse(Note note) {

        this.id = note.getId();

        this.customerId = note.getCustomer().getId();
        this.customerName = note.getCustomer().getFullName();

        this.content = note.getContent();

        this.createdById = note.getCreatedBy().getId();
        this.createdByName = note.getCreatedBy().getFullName();

        if (note.getUpdatedBy() != null) {
            this.updatedById = note.getUpdatedBy().getId();
            this.updatedByName = note.getUpdatedBy().getFullName();
        } else {
            this.updatedById = null;
            this.updatedByName = null;
        }

        this.createdAt = note.getCreatedAt();
        this.updatedAt = note.getUpdatedAt();
        this.version = note.getVersion();
    }

    public Long getId() {
        return id;
    }

    public Long getCustomerId() {
        return customerId;
    }

    public String getCustomerName() {
        return customerName;
    }

    public String getContent() {
        return content;
    }

    public Long getCreatedById() {
        return createdById;
    }

    public String getCreatedByName() {
        return createdByName;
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
