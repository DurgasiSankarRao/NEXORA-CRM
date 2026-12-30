
package com.nexora.backend.config;

import java.io.IOException;
import java.util.Collections;
import java.util.Objects;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import com.nexora.backend.auth.JwtService;
import com.nexora.backend.entity.User;
import com.nexora.backend.service.UserService;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final UserService userService;

    public JwtAuthenticationFilter(
            JwtService jwtService,
            UserService userService) {

        this.jwtService = jwtService;
        this.userService = userService;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain)

            throws ServletException, IOException {

        String authHeader =
                request.getHeader("Authorization");

        if (authHeader == null
                || !authHeader.startsWith("Bearer ")) {

            filterChain.doFilter(request, response);
            return;
        }

        String token = authHeader.substring(7);

        try {

            if (SecurityContextHolder.getContext()
                    .getAuthentication() == null) {

                // Validate the token and extract claims once.

                Claims claims =
                        jwtService.parseClaims(token);

                String email = claims.getSubject();

                Long tokenUserId =
                        jwtService.extractUserId(claims);

                Long tokenVersion =
                        jwtService.extractTokenVersion(claims);

                if (email != null && !email.isBlank()) {

                    User user = userService
                            .getUserByEmail(email)
                            .orElse(null);

                    if (user != null

                            && Objects.equals(
                                    user.getId(),
                                    tokenUserId)

                            && Boolean.TRUE.equals(
                                    user.getActive())

                            && user.getRole() != null

                            && user.getRole().getName() != null

                            && Objects.equals(
                                    user.getTokenVersion(),
                                    tokenVersion)

                            && Objects.equals(
                                    user.getEmail(),
                                    email)) {

                        // Always use the current database role.

                        String role =
                                user.getRole().getName().name();

                        SimpleGrantedAuthority authority =

                                new SimpleGrantedAuthority(
                                        "ROLE_" + role);

                        UsernamePasswordAuthenticationToken
                                authentication =

                                new UsernamePasswordAuthenticationToken(

                                        user.getEmail(),

                                        null,

                                        Collections.singletonList(
                                                authority)
                                );

                        SecurityContextHolder.getContext()
                                .setAuthentication(authentication);
                    }
                }
            }

        } catch (JwtException | IllegalArgumentException e) {

            SecurityContextHolder.clearContext();
        }

        filterChain.doFilter(request, response);
    }
}
