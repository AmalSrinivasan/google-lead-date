
package com.inetz.googlesheetleadsync.serviceimpl;

import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.inetz.googlesheetleadsync.entity.User;
import com.inetz.googlesheetleadsync.entity.Permission;
import com.inetz.googlesheetleadsync.entity.Role;
import com.inetz.googlesheetleadsync.repository.UserRepository;
import com.inetz.googlesheetleadsync.security.AccessService;
import com.inetz.googlesheetleadsync.service.UserService;

@Service
@PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
public class UserServiceImpl implements UserService {

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final AccessService access;

    public UserServiceImpl(
            UserRepository users,
            PasswordEncoder encoder,
            AccessService access) {

        this.users = users;
        this.encoder = encoder;
        this.access = access;
    }

    private User findUser(Long id) {

        return users.findById(id)
            .orElseThrow(() ->
                new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "User not found"
                )
            );
    }

    private UserResponse response(User user) {


        return new UserResponse(
            user.getId(),
            user.getName(),
            user.getEmail(),
            user.getPhone(),
            user.getRole(),
            user.getProgramType(),
            user.isActive(),
            user.isAutoAssignmentEnabled(),
            user.getLastAssignedAt(),
            Set.copyOf(user.effectivePermissions())
        );
    }

    // Check who can create which role.
    private void checkCreationRole(Role requestedRole) {

        Role callerRole = access.currentUser().getRole();

        if (requestedRole == Role.SUPER_ADMIN) {
            throw new AccessDeniedException(
                "SUPER_ADMIN cannot be created through API"
            );
        }

        if (requestedRole == Role.ADMIN &&
                callerRole != Role.SUPER_ADMIN) {

            throw new AccessDeniedException(
                "Only SUPER_ADMIN can create ADMIN users"
            );
        }

        if (requestedRole == Role.COUNSELLOR &&
                callerRole != Role.SUPER_ADMIN &&
                callerRole != Role.ADMIN) {

            throw new AccessDeniedException(
                "Only administrators can create counsellor users"
            );
        }
    }

    // Check which accounts can be managed.
    private void checkManageRole(Role targetRole) {

        Role callerRole = access.currentUser().getRole();

        if (targetRole == Role.SUPER_ADMIN) {
            throw new AccessDeniedException(
                "SUPER_ADMIN account cannot be modified here"
            );
        }

        if (callerRole == Role.ADMIN &&
                targetRole != Role.COUNSELLOR) {

            throw new AccessDeniedException(
                "ADMIN can manage only COUNSELLOR accounts"
            );
        }

        if (callerRole != Role.SUPER_ADMIN &&
                callerRole != Role.ADMIN) {

            throw new AccessDeniedException(
                "Administrator access required"
            );
        }
    }

    // Assign default permissions based on role.
    private Set<Permission> defaultPermissions(Role role) {

        if (role == Role.ADMIN) {

            return EnumSet.of(
                Permission.LEAD_VIEW,
                Permission.LEAD_CREATE,
                Permission.LEAD_UPDATE,
                Permission.LEAD_ASSIGN,
                Permission.LEAD_TRANSFER,

                Permission.COUNSELLOR_VIEW,
                Permission.COUNSELLOR_CREATE,
                Permission.COUNSELLOR_UPDATE,

                Permission.FOLLOWUP_VIEW,
                Permission.FOLLOWUP_CREATE,
                Permission.FOLLOWUP_UPDATE,

                Permission.EMAIL_VIEW,
                Permission.EMAIL_SEND,

                Permission.ANALYTICS_VIEW,
                Permission.AI_ASSISTANT_USE
            );
        }

        // COUNSELLOR permissions.
        // Business APIs must still check record ownership.
        return EnumSet.of(
            Permission.COUNSELLOR_VIEW,
            Permission.LEAD_VIEW,
            Permission.LEAD_UPDATE,
            Permission.FOLLOWUP_VIEW,
            Permission.FOLLOWUP_CREATE,
            Permission.FOLLOWUP_UPDATE,
            Permission.EMAIL_VIEW
        );
    }

    // SUPER_ADMIN creates ADMIN or COUNSELLOR.
    // ADMIN creates COUNSELLOR only.
    @Override
    @Transactional
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
    public UserResponse createUser(CreateUserRequest req) {

        if (req == null ||
                req.name() == null ||
                req.name().isBlank() ||
                req.email() == null ||
                req.email().isBlank() ||
                req.password() == null ||
                req.password().length() < 12 ||
                req.role() == null) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Name, email, role and password of " +
                "at least 12 characters are required"
            );
        }

        checkCreationRole(req.role());

        String email = req.email()
            .trim()
            .toLowerCase(Locale.ROOT);

        if (!email.matches(
                "^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Invalid email address"
            );
        }

        if (users.existsByEmailIgnoreCase(email)) {

            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Email already registered"
            );
        }

        User user = User.builder()
            .name(req.name().trim())
            .email(email)
            .password(encoder.encode(req.password()))
            .phone(req.phone())
            .role(req.role())
            .programType(programType(req.role(), req.programType()))
            .active(true)
            .tokenVersion(0)
            .build();

        user.getPermissions().addAll(
            defaultPermissions(req.role())
        );

        User saved = users.saveAndFlush(user);

        return response(saved);
    }

    // SUPER_ADMIN sees all users.
    // ADMIN sees counsellor accounts only.
    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
    public List<UserResponse> getAllUsers() {

        Role callerRole = access.currentUser().getRole();

        if (callerRole == Role.SUPER_ADMIN) {

            return users.findAll()
                .stream()
                .map(this::response)
                .toList();
        }

        return users.findByRole(Role.COUNSELLOR)
            .stream()
            .map(this::response)
            .toList();
    }

    // SUPER_ADMIN views any account.
    // ADMIN views counsellor accounts only.
    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
    public UserResponse getById(Long id) {

        User user = findUser(id);

        Role callerRole = access.currentUser().getRole();

        if (callerRole == Role.SUPER_ADMIN) {
            return response(user);
        }

        if (callerRole == Role.ADMIN &&
                user.getRole() == Role.COUNSELLOR) {

            return response(user);
        }

        throw new AccessDeniedException(
            "Not authorized to view this user"
        );
    }

 // =========================================
 // 1. DEACTIVATE USER
 // =========================================

 @Override
 @Transactional
 @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
 public UserResponse deactivateUser(Long id) {

     User user = findUser(id);

     // Preserve existing role restrictions.
     checkManageRole(user.getRole());

     if (user.isActive()) {

         user.setActive(false);

         // Invalidate existing JWT tokens.
         user.setTokenVersion(
             user.getTokenVersion() + 1
         );
     }

     return response(users.saveAndFlush(user));
 }


 // =========================================
 // 2. ACTIVATE USER
 // =========================================

 @Override
 @Transactional
 @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
 public UserResponse activateUser(Long id) {

     User user = findUser(id);

     // Preserve existing role restrictions.
     checkManageRole(user.getRole());

     if (!user.isActive()) {

         user.setActive(true);

         // Ensure previously issued tokens remain invalid.
         user.setTokenVersion(
             user.getTokenVersion() + 1
         );
     }

     return response(users.saveAndFlush(user));
 }


    @Override
    @Transactional
    public UserResponse updateUser(Long id, UpdateUserRequest request) {
        User user = findUser(id);
        checkManageRole(user.getRole());
        if (request == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "User details required");
        }
        if (request.name() != null) {
            if (request.name().isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Name required");
            }
            user.setName(request.name().trim());
        }
        if (request.email() != null) {
            String email = request.email().trim().toLowerCase(Locale.ROOT);
            if (!email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid email address");
            }
            users.findByEmailIgnoreCase(email).filter(other -> !other.getId().equals(id))
                .ifPresent(other -> { throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already registered"); });
            if (!email.equals(user.getEmail())) {
                user.setEmail(email);
                user.setTokenVersion(user.getTokenVersion() + 1);
            }
        }
        if (request.phone() != null) user.setPhone(request.phone());
        if (request.programType() != null) {
            user.setProgramType(programType(user.getRole(), request.programType()));
        }
        if (request.autoAssignmentEnabled() != null) {
            if (user.getRole() != Role.COUNSELLOR) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Assignment settings require COUNSELLOR role");
            }
            user.setAutoAssignmentEnabled(request.autoAssignmentEnabled());
        }
        return response(users.saveAndFlush(user));
    }

    private String programType(Role role, String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        if (role != Role.COUNSELLOR) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Program type requires COUNSELLOR role");
        }
        String programType = value.strip();
        if (programType.length() > 255) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Program type must be 255 characters or less");
        }
        return programType;
    }
}
