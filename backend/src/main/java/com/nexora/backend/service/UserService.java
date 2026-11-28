
package com.nexora.backend.service;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.nexora.backend.entity.Role;
import com.nexora.backend.entity.RoleType;
import com.nexora.backend.entity.User;
import com.nexora.backend.exception.ResourceNotFoundException;
import com.nexora.backend.repository.RoleRepository;
import com.nexora.backend.repository.UserRepository;

@Service
@Transactional
public class UserService {
	
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(
            UserRepository userRepository,
            RoleRepository roleRepository,
            PasswordEncoder passwordEncoder) {

        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public List<User> getAllUsers() {
        requireAdmin();
        return userRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Optional<User> getUserById(Long id) {
        requireAdmin();
        return userRepository.findById(id);
    }

    // Internal authentication lookup
    @Transactional(readOnly = true)
    public Optional<User> getUserByEmail(String email) {
        if (email == null || email.isBlank()) {
            return Optional.empty();
        }

        return userRepository.findByEmail(normalizeEmail(email));
    }

    public User saveUser(User user) {

        requireAdmin();

        if (user == null) {
            throw new IllegalArgumentException("User details are required");
        }

        if (user.getFullName() == null || user.getFullName().isBlank()) {
            throw new IllegalArgumentException("Full name is required");
        }

        if (user.getEmail() == null || user.getEmail().isBlank()) {
            throw new IllegalArgumentException("Email is required");
        }

        if (user.getPassword() == null || user.getPassword().isBlank()) {
            throw new IllegalArgumentException("User password is required");
        }

        if (user.getRole() == null || user.getRole().getId() == null) {
            throw new IllegalArgumentException("User role is required");
        }

        String fullName = user.getFullName().trim();
        String email = normalizeEmail(user.getEmail());

        if (fullName.length() > 100) {
            throw new IllegalArgumentException(
                    "Full name cannot exceed 100 characters");
        }

        if (email.length() > 150) {
            throw new IllegalArgumentException(
                    "Email cannot exceed 150 characters");
        }

        if (user.getPassword().length() < 8
                || user.getPassword().length() > 72
                || !user.getPassword().matches(
                        "^(?=.*[A-Z])(?=.*[a-z])(?=.*\\d)(?=.*[^A-Za-z0-9]).+$")) {

            throw new IllegalArgumentException(
                    "Password must be 8-72 characters and contain uppercase, lowercase, number, and special character");
        }

        if (userRepository.existsByEmail(email)) {
            throw new IllegalArgumentException(
                    "An account with this email address already exists");
        }

        Long roleId = user.getRole().getId();

        Role role = roleRepository.findById(roleId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Role not found"));

        user.setFullName(fullName);
        user.setEmail(email);

        if (user.getPhone() != null) {
            String phone = user.getPhone().trim();
            user.setPhone(phone.isEmpty() ? null : phone);

            if (user.getPhone() != null
                    && !user.getPhone().matches("^\\+?[0-9]{10,15}$")) {
                throw new IllegalArgumentException(
                        "Phone number must contain 10 to 15 digits, with an optional leading +");
            }
        }

        user.setRole(role);
        user.setPassword(passwordEncoder.encode(user.getPassword()));
        user.setActive(true);

        return userRepository.save(user);
    }

    @Transactional(readOnly = true)
    public boolean emailExists(String email) {
        if (email == null || email.isBlank()) {
            return false;
        }

        return userRepository.existsByEmail(normalizeEmail(email));
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private void requireAdmin() {

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication.getName() == null) {

            throw new AccessDeniedException(
                    "Authentication is required");
        }

        User currentUser = userRepository
                .findByEmail(authentication.getName())
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Authenticated user not found"));

        if (currentUser.getRole() == null
                || currentUser.getRole().getName() != RoleType.ADMIN) {

            throw new AccessDeniedException(
                    "Only an Admin can manage users");
        }
    }
}
