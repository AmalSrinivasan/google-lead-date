
package com.inetz.googlesheetleadsync.service;

import java.util.List;
import java.util.Set;

import com.inetz.googlesheetleadsync.entity.Permission;
import com.inetz.googlesheetleadsync.entity.Role;

public interface UserService {

    record CreateUserRequest(
        String name,
        String email,
        String password,
        String phone,
        Role role,
        String programType
    ) {}

    record UserResponse(
        Long id,
        String name,
        String email,
        String phone,
        Role role,
        String programType,
        boolean active,
        boolean autoAssignmentEnabled,
        java.time.LocalDateTime lastAssignedAt,
        Set<Permission> permissions
    ) {}

    record UpdateUserRequest(String name, String email, String phone,
                             Boolean autoAssignmentEnabled, String programType) {}

    UserResponse updateUser(Long id, UpdateUserRequest request);

    UserResponse createUser(CreateUserRequest request);

    List<UserResponse> getAllUsers();

    UserResponse getById(Long id);

    UserResponse deactivateUser(Long id);

    // New method
    UserResponse activateUser(Long id);
}
