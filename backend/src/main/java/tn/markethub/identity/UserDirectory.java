package tn.markethub.identity;

import java.util.UUID;

/**
 * Public read API of the identity module, used by other modules instead of their own user tables.
 */
public interface UserDirectory {

    UserInfo get(UUID userId);
}

