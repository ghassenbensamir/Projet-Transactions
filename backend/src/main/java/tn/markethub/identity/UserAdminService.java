package tn.markethub.identity;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Public administration API of the identity module.
 */
public interface UserAdminService {

    List<UserInfo> list();

    UserInfo approve(UUID userId);

    UserInfo updateStatus(UUID userId, UserStatus status);

    UserInfo create(CreateUserCommand command);

    record CreateUserCommand(
            String email,
            String fullName,
            String rawPassword,
            Set<UserRole> roles,
            UserStatus status
    ) {
    }
}
