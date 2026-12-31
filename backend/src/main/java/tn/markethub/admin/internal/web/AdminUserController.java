package tn.markethub.admin.internal.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.markethub.identity.UserAdminService;
import tn.markethub.identity.UserInfo;
import tn.markethub.identity.UserStatus;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin/users")
@PreAuthorize("hasRole('ADMIN')")
public class AdminUserController {

    private final UserAdminService userAdminService;

    public AdminUserController(UserAdminService userAdminService) {
        this.userAdminService = userAdminService;
    }

    @GetMapping
    public List<UserInfo> list() {
        return userAdminService.list();
    }

    @PatchMapping("/{id}")
    public UserInfo updateStatus(@PathVariable UUID id, @Valid @RequestBody UpdateStatusRequest request) {
        return userAdminService.updateStatus(id, request.status());
    }

    @PostMapping("/{id}/approve")
    public UserInfo approve(@PathVariable UUID id) {
        return userAdminService.approve(id);
    }

    public record UpdateStatusRequest(@NotNull UserStatus status) {
    }
}

