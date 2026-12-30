
package com.nexora.backend.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Positive;

public class AssignManagerRequest {

    @Positive(message = "Manager ID must be greater than zero")
    private Long managerId;

    private boolean managerIdProvided;

    public AssignManagerRequest() {
    }

    public Long getManagerId() {
        return managerId;
    }

    public void setManagerId(Long managerId) {
        this.managerId = managerId;
        this.managerIdProvided = true;
    }

    @JsonIgnore
    @AssertTrue(message = "Manager ID field is required; use null to remove the manager")
    public boolean isManagerIdProvided() {
        return managerIdProvided;
    }
}
