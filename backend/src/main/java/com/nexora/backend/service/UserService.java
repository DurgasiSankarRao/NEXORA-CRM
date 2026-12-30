
package com.nexora.backend.service;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.nexora.backend.dto.UpdateUserRequest;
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

    // =========================================================
    // USER RETRIEVAL
    // =========================================================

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

    // Internal authentication lookup.
    @Transactional(readOnly = true)
    public Optional<User> getUserByEmail(String email) {

        if (email == null || email.isBlank()) {
            return Optional.empty();
        }

        return userRepository.findByEmail(normalizeEmail(email));
    }

    @Transactional(readOnly = true)
    public boolean emailExists(String email) {

        if (email == null || email.isBlank()) {
            return false;
        }

        return userRepository.existsByEmail(normalizeEmail(email));
    }

    // =========================================================
    // TEAM MEMBER RETRIEVAL
    // =========================================================

    @Transactional(readOnly = true)
    public List<User> getTeamMembers() {

        User currentUser = getAuthenticatedUser();

        RoleType role = currentUser.getRole().getName();

        if (role == RoleType.ADMIN) {

            return userRepository
                    .findByRole_NameAndActiveTrue(
                            RoleType.SALES_EXECUTIVE);
        }

        if (role == RoleType.SALES_MANAGER) {

            return userRepository
                    .findByManager_IdAndActiveTrue(
                            currentUser.getId())
                    .stream()
                    .filter(user ->
                            user.getRole() != null
                            && user.getRole().getName()
                                    == RoleType.SALES_EXECUTIVE)
                    .toList();
        }

        throw new AccessDeniedException(
                "Only Admins and Sales Managers can view team members");
    }

    // =========================================================
    // USER CREATION
    // =========================================================

    public User saveUser(User user) {

        return saveUser(user, null);
    }

    public User saveUser(User user, Long managerId) {

        lockAdminAccounts();

        requireAdmin();

        if (user == null) {
            throw new IllegalArgumentException(
                    "User details are required");
        }

        if (user.getId() != null) {
            throw new IllegalArgumentException(
                    "User ID must not be provided when creating a user");
        }

        String fullName = validateFullName(user.getFullName());

        String email = validateEmail(user.getEmail());

        String phone = validatePhone(user.getPhone());

        validatePassword(user.getPassword());

        if (user.getRole() == null
                || user.getRole().getId() == null) {

            throw new IllegalArgumentException(
                    "User role is required");
        }

        if (userRepository.existsByEmail(email)) {

            throw new IllegalArgumentException(
                    "An account with this email address already exists");
        }

        Role role = findRole(user.getRole().getId());

        User manager = validateManager(
                role.getName(),
                managerId,
                null);

        user.setFullName(fullName);
        user.setEmail(email);
        user.setPhone(phone);
        user.setRole(role);
        user.setManager(manager);

        user.setPassword(
                passwordEncoder.encode(user.getPassword()));

        user.setActive(true);
        user.setTokenVersion(0L);

        return prepareResponse(
                userRepository.saveAndFlush(user));
    }

    // =========================================================
    // USER PROFILE UPDATE
    // =========================================================

    public User updateUser(
            Long userId,
            UpdateUserRequest request) {

        lockAdminAccounts();

        User currentAdmin = requireAdmin();

        if (request == null) {
            throw new IllegalArgumentException(
                    "User details are required");
        }

        User user = findUserForUpdate(userId);

        String fullName = validateFullName(
                request.getFullName());

        String email = validateEmail(
                request.getEmail());

        String phone = validatePhone(
                request.getPhone());

        Role newRole = findRole(
                request.getRoleId());

        RoleType oldRoleType = user.getRole().getName();

        RoleType newRoleType = newRole.getName();

        boolean roleChanged =
                oldRoleType != newRoleType;

        boolean emailChanged =
                !Objects.equals(user.getEmail(), email);

        if (userRepository.existsByEmailAndIdNot(
                email, user.getId())) {

            throw new IllegalArgumentException(
                    "An account with this email address already exists");
        }

        if (roleChanged) {

            if (Objects.equals(
                    currentAdmin.getId(), user.getId())) {

                throw new IllegalArgumentException(
                        "You cannot change your own role");
            }

            if (oldRoleType == RoleType.ADMIN
                    && Boolean.TRUE.equals(user.getActive())) {

                ensureAnotherActiveAdmin();
            }

            if (oldRoleType == RoleType.SALES_MANAGER
                    && userRepository.existsByManager_Id(
                            user.getId())) {

                throw new IllegalArgumentException(
                        "Reassign all team members before changing this manager's role");
            }

            // Only Sales Executives can have a manager.
            if (newRoleType != RoleType.SALES_EXECUTIVE) {

                user.setManager(null);
            }
        }

        user.setFullName(fullName);
        user.setEmail(email);
        user.setPhone(phone);
        user.setRole(newRole);

        if (roleChanged || emailChanged) {

            invalidateTokens(user);
        }

        return prepareResponse(
                userRepository.saveAndFlush(user));
    }

    // =========================================================
    // ACCOUNT ACTIVATION AND DEACTIVATION
    // =========================================================

    public User updateUserStatus(
            Long userId,
            Boolean active) {

        lockAdminAccounts();

        User currentAdmin = requireAdmin();

        if (active == null) {

            throw new IllegalArgumentException(
                    "Active status is required");
        }

        User user = findUserForUpdate(userId);

        if (Objects.equals(user.getActive(), active)) {

            return prepareResponse(user);
        }

        if (!active) {

            if (Objects.equals(
                    currentAdmin.getId(), user.getId())) {

                throw new IllegalArgumentException(
                        "You cannot deactivate your own account");
            }

            if (user.getRole().getName() == RoleType.ADMIN) {

                ensureAnotherActiveAdmin();
            }

            if (user.getRole().getName()
                    == RoleType.SALES_MANAGER

                    && userRepository
                            .existsByManager_IdAndActiveTrue(
                                    user.getId())) {

                throw new IllegalArgumentException(
                        "Reassign active team members before deactivating this manager");
            }

        } else {

            if (user.getRole().getName()
                    == RoleType.SALES_EXECUTIVE

                    && user.getManager() != null) {

                validateManager(
                        RoleType.SALES_EXECUTIVE,
                        user.getManager().getId(),
                        user.getId());
            }
        }

        user.setActive(active);

        invalidateTokens(user);

        return prepareResponse(
                userRepository.saveAndFlush(user));
    }

    // =========================================================
    // MANAGER ASSIGNMENT
    // =========================================================

    public User assignManager(
            Long userId,
            Long managerId) {

        lockAdminAccounts();

        requireAdmin();

        User user = findUserForUpdate(userId);

        if (user.getRole().getName()
                != RoleType.SALES_EXECUTIVE) {

            throw new IllegalArgumentException(
                    "Only Sales Executives can be assigned to a Sales Manager");
        }

        User manager = validateManager(
                user.getRole().getName(),
                managerId,
                user.getId());

        Long existingManagerId =
                user.getManager() == null
                        ? null
                        : user.getManager().getId();

        if (Objects.equals(existingManagerId, managerId)) {

            return prepareResponse(user);
        }

        user.setManager(manager);

        invalidateTokens(user);

        return prepareResponse(
                userRepository.saveAndFlush(user));
    }

    // =========================================================
    // ADMINISTRATIVE PASSWORD RESET
    // =========================================================

    public void resetPassword(
            Long userId,
            String newPassword) {

        lockAdminAccounts();

        requireAdmin();

        User user = findUserForUpdate(userId);

        validatePassword(newPassword);

        if (passwordEncoder.matches(
                newPassword, user.getPassword())) {

            throw new IllegalArgumentException(
                    "New password must be different from the current password");
        }

        user.setPassword(
                passwordEncoder.encode(newPassword));

        invalidateTokens(user);

        userRepository.saveAndFlush(user);
    }

    // =========================================================
    // MANAGER VALIDATION
    // =========================================================

    private User validateManager(
            RoleType userRole,
            Long managerId,
            Long userId) {

        if (managerId == null) {
            return null;
        }

        if (managerId <= 0) {

            throw new IllegalArgumentException(
                    "Manager ID must be greater than zero");
        }

        if (userRole != RoleType.SALES_EXECUTIVE) {

            throw new IllegalArgumentException(
                    "Only Sales Executives can have an assigned manager");
        }

        if (Objects.equals(userId, managerId)) {

            throw new IllegalArgumentException(
                    "A user cannot be assigned as their own manager");
        }

        User manager = findUserForUpdate(managerId);

        if (manager.getRole() == null
                || manager.getRole().getName()
                        != RoleType.SALES_MANAGER) {

            throw new IllegalArgumentException(
                    "Assigned user must have the Sales Manager role");
        }

        if (!Boolean.TRUE.equals(manager.getActive())) {

            throw new IllegalArgumentException(
                    "Assigned manager must have an active account");
        }

        return manager;
    }

    // =========================================================
    // FIELD VALIDATION
    // =========================================================

    private String validateFullName(String fullName) {

        if (fullName == null || fullName.isBlank()) {

            throw new IllegalArgumentException(
                    "Full name is required");
        }

        String normalizedName = fullName.trim();

        if (normalizedName.length() > 100) {

            throw new IllegalArgumentException(
                    "Full name cannot exceed 100 characters");
        }

        return normalizedName;
    }

    private String validateEmail(String email) {

        if (email == null || email.isBlank()) {

            throw new IllegalArgumentException(
                    "Email is required");
        }

        String normalizedEmail = normalizeEmail(email);

        if (normalizedEmail.length() > 150) {

            throw new IllegalArgumentException(
                    "Email cannot exceed 150 characters");
        }

        if (!normalizedEmail.matches(
                "^[^\\s@]+@[^\\s@]+$")) {

            throw new IllegalArgumentException(
                    "Please provide a valid email address");
        }

        return normalizedEmail;
    }

    private String validatePhone(String phone) {

        if (phone == null || phone.isBlank()) {

            return null;
        }

        String normalizedPhone = phone.trim();

        if (!normalizedPhone.matches(
                "^\\+?[0-9]{10,15}$")) {

            throw new IllegalArgumentException(
                    "Phone number must contain 10 to 15 digits, with an optional leading +");
        }

        return normalizedPhone;
    }

    private void validatePassword(String password) {

        if (password == null || password.isBlank()) {

            throw new IllegalArgumentException(
                    "User password is required");
        }

        if (password.length() < 8
                || password.length() > 72

                || !password.matches(
                        "^(?=.*[A-Z])(?=.*[a-z])(?=.*\\d)(?=.*[^A-Za-z0-9]).+$")) {

            throw new IllegalArgumentException(
                    "Password must be 8-72 characters and contain uppercase, lowercase, number, and special character");
        }

        if (password.getBytes(
                StandardCharsets.UTF_8).length > 72) {

            throw new IllegalArgumentException(
                    "Password must not exceed 72 bytes");
        }
    }

    private String normalizeEmail(String email) {

        return email.trim().toLowerCase(Locale.ROOT);
    }

    // =========================================================
    // DATABASE LOOKUP AND LOCKING
    // =========================================================

    private Role findRole(Long roleId) {

        if (roleId == null || roleId <= 0) {

            throw new IllegalArgumentException(
                    "A valid role ID is required");
        }

        return roleRepository.findById(roleId)

                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Role not found"));
    }

    private User findUserForUpdate(Long userId) {

        if (userId == null || userId <= 0) {

            throw new IllegalArgumentException(
                    "A valid user ID is required");
        }

        return userRepository.findByIdForUpdate(userId)

                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "User not found"));
    }

    private void lockAdminAccounts() {

        userRepository.findAllByRoleForUpdate(
                RoleType.ADMIN);
    }

    private void ensureAnotherActiveAdmin() {

        long activeAdmins =
                userRepository.countByRole_NameAndActiveTrue(
                        RoleType.ADMIN);

        if (activeAdmins <= 1) {

            throw new IllegalArgumentException(
                    "The system must retain at least one active Admin");
        }
    }

    // =========================================================
    // JWT SESSION INVALIDATION
    // =========================================================

    private void invalidateTokens(User user) {

        Long currentVersion = user.getTokenVersion();

        if (currentVersion == null) {

            currentVersion = 0L;
        }

        user.setTokenVersion(
                Math.incrementExact(currentVersion));
    }

    // =========================================================
    // RESPONSE PREPARATION
    // =========================================================

    private User prepareResponse(User user) {

        // Initialize manager details inside the transaction.
        // Required because Open Session in View is disabled.

        if (user.getManager() != null) {

            user.getManager().getFullName();
        }

        return user;
    }

    // =========================================================
    // AUTHENTICATION AND AUTHORIZATION
    // =========================================================

    private User getAuthenticatedUser() {

        Authentication authentication =
                SecurityContextHolder.getContext()
                        .getAuthentication();

        if (authentication == null

                || !authentication.isAuthenticated()

                || authentication.getName() == null

                || authentication.getName().isBlank()) {

            throw new AccessDeniedException(
                    "Authentication is required");
        }

        User currentUser = userRepository

                .findByEmail(
                        normalizeEmail(authentication.getName()))

                .orElseThrow(() ->
                        new AccessDeniedException(
                                "Authenticated user not found"));

        if (!Boolean.TRUE.equals(currentUser.getActive())) {

            throw new AccessDeniedException(
                    "User account is inactive");
        }

        if (currentUser.getRole() == null

                || currentUser.getRole().getName() == null) {

            throw new AccessDeniedException(
                    "User role is not configured");
        }

        return currentUser;
    }

    private User requireAdmin() {

        User currentUser = getAuthenticatedUser();

        if (currentUser.getRole().getName()
                != RoleType.ADMIN) {

            throw new AccessDeniedException(
                    "Only an Admin can manage users");
        }

        return currentUser;
    }
}
