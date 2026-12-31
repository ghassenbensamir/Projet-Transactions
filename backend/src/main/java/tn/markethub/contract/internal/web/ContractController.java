package tn.markethub.contract.internal.web;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.markethub.contract.ContractFacade.AcceptanceInfo;
import tn.markethub.contract.ContractFacade.ContractInfo;
import tn.markethub.contract.ContractFacade.VerificationResult;
import tn.markethub.contract.internal.service.ContractService;
import tn.markethub.shared.AuthPrincipal;

import java.util.UUID;

@RestController
@RequestMapping("/api/contracts")
public class ContractController {

    private final ContractService contractService;

    public ContractController(ContractService contractService) {
        this.contractService = contractService;
    }

    @GetMapping("/{id}")
    public ContractInfo get(@PathVariable UUID id, @AuthenticationPrincipal AuthPrincipal principal) {
        return contractService.get(id, principal.userId(), principal.isAdmin());
    }

    @GetMapping("/{id}/pdf")
    public ResponseEntity<byte[]> pdf(@PathVariable UUID id, @AuthenticationPrincipal AuthPrincipal principal) {
        byte[] bytes = contractService.pdf(id, principal.userId(), principal.isAdmin());
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"contract-" + id + ".pdf\"")
                .body(bytes);
    }

    @GetMapping("/{id}/verify")
    public VerificationResult verify(@PathVariable UUID id, @AuthenticationPrincipal AuthPrincipal principal) {
        return contractService.verify(id, principal.userId(), principal.isAdmin());
    }

    @PostMapping("/{id}/accept")
    public AcceptanceInfo accept(@PathVariable UUID id,
                                 @AuthenticationPrincipal AuthPrincipal principal,
                                 HttpServletRequest request) {
        return contractService.accept(id, principal.userId(), clientIp(request));
    }

    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
