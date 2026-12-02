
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
        Long counsellorId
    ) {}

    record UserResponse(
        Long id,
        String name,
        String email,
        String phone,
        Role role,
        Long counsellorId,
        boolean active,
        Set<Permission> permissions
    ) {}

    UserResponse createUser(CreateUserRequest request);

    List<UserResponse> getAllUsers();

    UserResponse getById(Long id);

    UserResponse deactivateUser(Long id);

    // New method
    UserResponse activateUser(Long id);
}
