package tn.markethub.shared;

import java.io.Serializable;
import java.util.Set;
import java.util.UUID;

/**
 * Authenticated principal placed in the Spring Security context by the JWT authentication converter.
 */
public record AuthPrincipal(UUID userId, String email, Set<String> roles) implements Serializable {

    public boolean isAdmin() {
        return roles.contains("ADMIN");
    }
}

