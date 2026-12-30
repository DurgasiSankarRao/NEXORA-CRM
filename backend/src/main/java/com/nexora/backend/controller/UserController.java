
package com.nexora.backend.controller;

import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.nexora.backend.dto.AssignManagerRequest;
import com.nexora.backend.dto.CreateUserRequest;
import com.nexora.backend.dto.ResetPasswordRequest;
import com.nexora.backend.dto.UpdateUserRequest;
import com.nexora.backend.dto.UpdateUserStatusRequest;
import com.nexora.backend.entity.Role;
import com.nexora.backend.entity.User;
import com.nexora.backend.exception.ResourceNotFoundException;
import com.nexora.backend.service.UserService;

@RestController
@RequestMapping("/api/users")
@PreAuthorize("hasRole('ADMIN')")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {

        this.userService = userService;
    }

    // =========================================================
    // GET ALL USERS
    // =========================================================

    @GetMapping
    public List<UserResponse> getAllUsers() {

        return userService.getAllUsers()

                .stream()

                .map(this::convertToResponse)

                .toList();
    }

    // =========================================================
    // GET USER BY ID
    // =========================================================

    @GetMapping("/{id}")
    public UserResponse getUserById(
            @PathVariable Long id) {

        User user = userService.getUserById(id)

                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "User not found with ID: " + id));

        return convertToResponse(user);
    }

    // =========================================================
    // CREATE USER
    // =========================================================

    @PostMapping
    public ResponseEntity<UserResponse> createUser(

            @Valid @RequestBody CreateUserRequest request) {

        Role role = new Role();

        role.setId(request.getRoleId());

        User user = new User();

        user.setFullName(request.getFullName());

        user.setEmail(request.getEmail());

        user.setPassword(request.getPassword());

        user.setPhone(request.getPhone());

        user.setRole(role);

        User savedUser = userService.saveUser(

                user,

                request.getManagerId()
        );

        return ResponseEntity

                .status(HttpStatus.CREATED)

                .body(convertToResponse(savedUser));
    }

    // =========================================================
    // UPDATE USER DETAILS
    // =========================================================

    @PutMapping("/{id}")
    public UserResponse updateUser(

            @PathVariable Long id,

            @Valid @RequestBody UpdateUserRequest request) {

        User updatedUser = userService.updateUser(

                id,

                request
        );

        return convertToResponse(updatedUser);
    }

    // =========================================================
    // ACTIVATE OR DEACTIVATE USER
    // =========================================================

    @PatchMapping("/{id}/status")
    public UserResponse updateUserStatus(

            @PathVariable Long id,

            @Valid @RequestBody UpdateUserStatusRequest request) {

        User updatedUser = userService.updateUserStatus(

                id,

                request.getActive()
        );

        return convertToResponse(updatedUser);
    }

    // =========================================================
    // ASSIGN OR REMOVE MANAGER
    // =========================================================

    @PatchMapping("/{id}/manager")
    public UserResponse assignManager(

            @PathVariable Long id,

            @Valid @RequestBody AssignManagerRequest request) {

        User updatedUser = userService.assignManager(

                id,

                request.getManagerId()
        );

        return convertToResponse(updatedUser);
    }

    // =========================================================
    // RESET USER PASSWORD
    // =========================================================

    @PatchMapping("/{id}/password")
    public ResponseEntity<Void> resetPassword(

            @PathVariable Long id,

            @Valid @RequestBody ResetPasswordRequest request) {

        userService.resetPassword(

                id,

                request.getNewPassword()
        );

        return ResponseEntity.noContent().build();
    }

    // =========================================================
    // CONVERT USER ENTITY TO SAFE RESPONSE
    // =========================================================

    private UserResponse convertToResponse(User user) {

        User manager = user.getManager();

        return new UserResponse(

                user.getId(),

                user.getFullName(),

                user.getEmail(),

                user.getPhone(),

                user.getRole().getName().name(),

                user.getActive(),

                manager != null
                        ? manager.getId()
                        : null,

                manager != null
                        ? manager.getFullName()
                        : null
        );
    }
}
