package tn.markethub;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

/**
 * Enforces the modular monolith boundaries: modules may only use other modules' public API
 * (base package types), and no dependency cycle is allowed.
 */
class ModularityTest {

    @Test
    void modulesRespectTheirBoundaries() {
        ApplicationModules modules = ApplicationModules.of(MarketHubApplication.class);
        modules.verify();
    }
}

