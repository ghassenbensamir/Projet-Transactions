package tn.markethub.admin.internal.web;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.markethub.shared.ApiException;
import tn.markethub.shared.PlatformSettings;

import java.util.Map;

@RestController
@RequestMapping("/api/admin/settings")
@PreAuthorize("hasRole('ADMIN')")
public class AdminSettingsController {

    private final PlatformSettings platformSettings;

    public AdminSettingsController(PlatformSettings platformSettings) {
        this.platformSettings = platformSettings;
    }

    @GetMapping
    public Map<String, String> get() {
        return platformSettings.all();
    }

    @PutMapping
    public Map<String, String> update(@RequestBody Map<String, String> settings) {
        if (settings == null) {
            throw ApiException.badRequest("Settings body is required");
        }
        settings.forEach((key, value) -> {
            if (value == null) {
                throw ApiException.badRequest("Value for " + key + " is required");
            }
            platformSettings.set(key, value.trim());
        });
        return platformSettings.all();
    }
}

