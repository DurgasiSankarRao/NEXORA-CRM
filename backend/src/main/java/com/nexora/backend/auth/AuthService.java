
package com.nexora.backend.auth;

import java.nio.charset.StandardCharsets;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.nexora.backend.entity.User;
import com.nexora.backend.service.UserService;

@Service
public class AuthService {

    private final UserService userService;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(
            UserService userService,
            PasswordEncoder passwordEncoder,
            JwtService jwtService) {

        this.userService = userService;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    public LoginResponse login(LoginRequest request) {

        if (request == null

                || request.getEmail() == null

                || request.getEmail().isBlank()

                || request.getPassword() == null

                || request.getPassword().isBlank()) {

            throw new InvalidLoginException(
                    "Invalid email or password");
        }

        String password = request.getPassword();

        // BCrypt supports a maximum of 72 password bytes.

        if (password.getBytes(
                StandardCharsets.UTF_8).length > 72) {

            throw new InvalidLoginException(
                    "Invalid email or password");
        }

        User user = userService

                .getUserByEmail(request.getEmail())

                .orElseThrow(() ->
                        new InvalidLoginException(
                                "Invalid email or password"));

        // Verify the supplied password.

        if (!passwordEncoder.matches(
                password, user.getPassword())) {

            throw new InvalidLoginException(
                    "Invalid email or password");
        }

        // Reject inactive accounts.

        if (!Boolean.TRUE.equals(user.getActive())) {

            throw new InvalidLoginException(
                    "Invalid email or password");
        }

        // Verify that the account has a valid role.

        if (user.getRole() == null

                || user.getRole().getName() == null) {

            throw new InvalidLoginException(
                    "Invalid email or password");
        }

        // Verify the account's token version.

        Long tokenVersion = user.getTokenVersion();

        if (tokenVersion == null || tokenVersion < 0) {

            throw new InvalidLoginException(
                    "Invalid email or password");
        }

        String role = user.getRole().getName().name();

        // Generate JWT using the current database token version.

        String token = jwtService.generateToken(

                user.getId(),

                user.getEmail(),

                role,

                tokenVersion
        );

        return new LoginResponse(

                user.getId(),

                user.getFullName(),

                user.getEmail(),

                role,

                token
        );
    }
}
