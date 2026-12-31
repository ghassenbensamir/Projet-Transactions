package tn.markethub.identity;

import java.util.Set;
import java.util.UUID;

public record UserInfo(
        UUID id,
        String email,
        String fullName,
        UserStatus status,
        Set<UserRole> roles
) {
}

