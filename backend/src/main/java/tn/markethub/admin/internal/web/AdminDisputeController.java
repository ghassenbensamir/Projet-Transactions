package tn.markethub.admin.internal.web;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.markethub.rental.RentalAdminService;
import tn.markethub.rental.RentalAdminService.RentalDisputeInfo;
import tn.markethub.shared.ApiException;
import tn.markethub.shared.AuthPrincipal;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin/disputes")
@PreAuthorize("hasRole('ADMIN')")
public class AdminDisputeController {

    private final RentalAdminService rentalAdminService;

    public AdminDisputeController(RentalAdminService rentalAdminService) {
        this.rentalAdminService = rentalAdminService;
    }

    @GetMapping
    public List<RentalDisputeInfo> list() {
        return rentalAdminService.listDisputes();
    }

    @PostMapping("/{id}/resolve")
    public RentalDisputeInfo resolve(@PathVariable UUID id,
                                     @AuthenticationPrincipal AuthPrincipal principal,
                                     @RequestBody ResolveRequest request) {
        if (request == null || request.resolution() == null) {
            throw ApiException.badRequest("resolution is required");
        }
        long capture;
        if ("RELEASE".equalsIgnoreCase(request.resolution())) {
            capture = 0;
        } else if ("CAPTURE".equalsIgnoreCase(request.resolution())) {
            if (request.captureCents() == null || request.captureCents() <= 0) {
                throw ApiException.badRequest("captureCents is required for a capture");
            }
            capture = request.captureCents();
        } else {
            throw ApiException.badRequest("resolution must be RELEASE or CAPTURE");
        }
        return rentalAdminService.resolveDispute(id, capture, principal.userId());
    }

    public record ResolveRequest(String resolution, Long captureCents) {
    }
}

