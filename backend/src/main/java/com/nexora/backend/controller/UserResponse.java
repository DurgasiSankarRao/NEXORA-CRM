
package com.nexora.backend.controller;

public class UserResponse {

    private Long id;

    private String fullName;

    private String email;

    private String phone;

    private String role;

    private Boolean active;

    private Long managerId;

    private String managerName;

    public UserResponse() {
    }

    // Existing constructor preserved for backward compatibility.
    public UserResponse(Long id,
                        String fullName,
                        String email,
                        String phone,
                        String role,
                        Boolean active) {

        this(id, fullName, email, phone, role, active, null, null);
    }

    // Extended constructor with manager information.
    public UserResponse(Long id,
                        String fullName,
                        String email,
                        String phone,
                        String role,
                        Boolean active,
                        Long managerId,
                        String managerName) {

        this.id = id;
        this.fullName = fullName;
        this.email = email;
        this.phone = phone;
        this.role = role;
        this.active = active;
        this.managerId = managerId;
        this.managerName = managerName;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public Boolean getActive() {
        return active;
    }

    public void setActive(Boolean active) {
        this.active = active;
    }

    public Long getManagerId() {
        return managerId;
    }

    public void setManagerId(Long managerId) {
        this.managerId = managerId;
    }

    public String getManagerName() {
        return managerName;
    }

    public void setManagerName(String managerName) {
        this.managerName = managerName;
    }
}
