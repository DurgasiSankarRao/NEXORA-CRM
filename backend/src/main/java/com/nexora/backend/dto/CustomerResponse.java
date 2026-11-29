
package com.nexora.backend.dto;

import java.time.LocalDateTime;

import com.nexora.backend.entity.CustomerStatus;

public class CustomerResponse {

    private Long id;
    private String fullName;
    private String email;
    private String phone;
    private String company;
    private CustomerStatus status;
    private String source;
    private String address;
    private String notes;

    private Long assignedToId;
    private String assignedToName;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public CustomerResponse() {
    }

    public CustomerResponse(
            Long id,
            String fullName,
            String email,
            String phone,
            String company,
            CustomerStatus status,
            String source,
            String address,
            String notes,
            Long assignedToId,
            String assignedToName,
            LocalDateTime createdAt,
            LocalDateTime updatedAt) {

        this.id = id;
        this.fullName = fullName;
        this.email = email;
        this.phone = phone;
        this.company = company;
        this.status = status;
        this.source = source;
        this.address = address;
        this.notes = notes;
        this.assignedToId = assignedToId;
        this.assignedToName = assignedToName;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public Long getId() {
        return id;
    }

    public String getFullName() {
        return fullName;
    }

    public String getEmail() {
        return email;
    }

    public String getPhone() {
        return phone;
    }

    public String getCompany() {
        return company;
    }

    public CustomerStatus getStatus() {
        return status;
    }

    public String getSource() {
        return source;
    }

    public String getAddress() {
        return address;
    }

    public String getNotes() {
        return notes;
    }

    public Long getAssignedToId() {
        return assignedToId;
    }

    public String getAssignedToName() {
        return assignedToName;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
