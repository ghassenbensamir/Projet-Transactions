package tn.markethub.identity.internal.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.crypto.password.PasswordEncoder;
import tn.markethub.identity.UserAdminService;
import tn.markethub.identity.UserInfo;
import tn.markethub.identity.UserRole;
import tn.markethub.identity.UserStatus;
import tn.markethub.identity.internal.domain.AppUserEntity;
import tn.markethub.identity.internal.domain.AppUserRepository;
import tn.markethub.shared.ApiException;

import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class UserAdminServiceImpl implements UserAdminService {

    private final AppUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserAdminServiceImpl(AppUserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserInfo> list() {
        return userRepository.findAll().stream().map(this::toInfo).toList();
    }

    @Override
    @Transactional
    public UserInfo approve(UUID userId) {
        AppUserEntity user = getUser(userId);
        user.setStatus(UserStatus.ACTIVE);
        return toInfo(user);
    }

    @Override
    @Transactional
    public UserInfo updateStatus(UUID userId, UserStatus status) {
        if (status == null) {
            throw ApiException.badRequest("Status is required");
        }
        AppUserEntity user = getUser(userId);
        user.setStatus(status);
        return toInfo(user);
    }

    @Override
    @Transactional
    public UserInfo create(CreateUserCommand command) {
        if (command == null || command.email() == null || command.email().isBlank()) {
            throw ApiException.badRequest("Email is required");
        }
        String email = command.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw ApiException.conflict("An account already exists for this email");
        }
        if (command.rawPassword() == null || command.rawPassword().length() < 8) {
            throw ApiException.badRequest("Password must contain at least 8 characters");
        }
        Set<UserRole> roles = command.roles();
        if (roles == null || roles.isEmpty()) {
            throw ApiException.badRequest("At least one role is required");
        }
        UserStatus status = command.status() == null ? UserStatus.ACTIVE : command.status();
        AppUserEntity user = new AppUserEntity(
                UUID.randomUUID(), email, passwordEncoder.encode(command.rawPassword()),
                command.fullName() == null ? "" : command.fullName().trim(), status, roles);
        userRepository.save(user);
        return toInfo(user);
    }

    private AppUserEntity getUser(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> ApiException.notFound("User not found"));
    }

    private UserInfo toInfo(AppUserEntity user) {
        return new UserInfo(user.getId(), user.getEmail(), user.getFullName(), user.getStatus(), user.getRoles());
    }
}
