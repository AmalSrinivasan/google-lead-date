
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

import com.inetz.googlesheetleadsync.entity.Counsellor;
import com.inetz.googlesheetleadsync.entity.Permission;
import com.inetz.googlesheetleadsync.entity.Role;
import com.inetz.googlesheetleadsync.entity.User;
import com.inetz.googlesheetleadsync.repository.CounsellorRepository;
import com.inetz.googlesheetleadsync.repository.UserRepository;
import com.inetz.googlesheetleadsync.security.AccessService;
import com.inetz.googlesheetleadsync.service.UserService;

@Service
@PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
public class UserServiceImpl implements UserService {

    private final UserRepository users;
    private final CounsellorRepository counsellors;
    private final PasswordEncoder encoder;
    private final AccessService access;

    public UserServiceImpl(
            UserRepository users,
            CounsellorRepository counsellors,
            PasswordEncoder encoder,
            AccessService access) {

        this.users = users;
        this.counsellors = counsellors;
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

        Long counsellorId =
            user.getCounsellor() == null
                ? null
                : user.getCounsellor().getId();

        return new UserResponse(
            user.getId(),
            user.getName(),
            user.getEmail(),
            user.getPhone(),
            user.getRole(),
            counsellorId,
            user.isActive(),
            Set.copyOf(user.getPermissions())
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

        Counsellor counsellor = null;

        if (req.role() == Role.COUNSELLOR) {

            if (req.counsellorId() == null) {

                throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Counsellor ID is required"
                );
            }

            counsellor = counsellors.findById(
                req.counsellorId()
            ).orElseThrow(() ->
                new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Counsellor not found"
                )
            );

            if (!counsellor.isActive()) {

                throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Counsellor is inactive"
                );
            }

            if (users.existsByCounsellor_Id(
                    counsellor.getId())) {

                throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Counsellor already has a login account"
                );
            }

        } else if (req.counsellorId() != null) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Only COUNSELLOR can have counsellorId"
            );
        }

        User user = User.builder()
            .name(req.name().trim())
            .email(email)
            .password(encoder.encode(req.password()))
            .phone(req.phone())
            .role(req.role())
            .counsellor(counsellor)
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

     // Update linked counsellor status.
     if (user.getRole() == Role.COUNSELLOR) {

         Counsellor counsellor = user.getCounsellor();

         if (counsellor != null) {
             counsellor.setActive(false);

             // Stop automatic lead assignment.
             counsellor.setAutoAssignmentEnabled(false);

             counsellors.save(counsellor);
         }
     }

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

     // Update linked counsellor status.
     if (user.getRole() == Role.COUNSELLOR) {

         Counsellor counsellor = user.getCounsellor();

         if (counsellor == null) {
             throw new ResponseStatusException(
                 HttpStatus.BAD_REQUEST,
                 "Counsellor profile is not linked to this user"
             );
         }

         counsellor.setActive(true);

         // Re-enable automatic lead assignment.
         counsellor.setAutoAssignmentEnabled(true);

         counsellors.save(counsellor);
     }

     if (!user.isActive()) {

         user.setActive(true);

         // Ensure previously issued tokens remain invalid.
         user.setTokenVersion(
             user.getTokenVersion() + 1
         );
     }

     return response(users.saveAndFlush(user));
 }

}
