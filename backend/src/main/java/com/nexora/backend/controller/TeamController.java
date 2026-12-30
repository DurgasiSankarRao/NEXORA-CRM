
package com.nexora.backend.controller;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.nexora.backend.entity.User;
import com.nexora.backend.service.UserService;

@RestController
@RequestMapping("/api/team")
@PreAuthorize("hasAnyRole('ADMIN', 'SALES_MANAGER')")
public class TeamController {

    private final UserService userService;

    public TeamController(UserService userService) {

        this.userService = userService;
    }

    @GetMapping("/members")
    public List<UserResponse> getTeamMembers() {

        return userService.getTeamMembers()

                .stream()

                .map(this::convertToResponse)

                .toList();
    }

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
