package tn.markethub.rental.internal.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tn.markethub.rental.internal.service.RentalModels.CreateRentalResult;
import tn.markethub.rental.internal.service.RentalModels.DateRange;
import tn.markethub.rental.internal.service.RentalModels.DepositCheckoutResult;
import tn.markethub.rental.internal.service.RentalModels.RentalView;
import tn.markethub.rental.internal.service.RentalService;
import tn.markethub.shared.AuthPrincipal;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class RentalController {

    private final RentalService rentalService;

    public RentalController(RentalService rentalService) {
        this.rentalService = rentalService;
    }

    @GetMapping("/rental-items/{id}/availability")
    public List<DateRange> availability(@PathVariable UUID id,
                                        @RequestParam(required = false) LocalDate from,
                                        @RequestParam(required = false) LocalDate to) {
        LocalDate start = from == null ? LocalDate.now() : from;
        LocalDate end = to == null ? start.plusDays(30) : to;
        return rentalService.availability(id, start, end);
    }

    @PostMapping("/rentals")
    public ResponseEntity<CreateRentalResult> create(@AuthenticationPrincipal AuthPrincipal principal,
                                                     @Valid @RequestBody CreateRentalRequest request) {
        CreateRentalResult result = rentalService.createRental(
                principal.userId(), request.itemId(), request.startDate(), request.endDate());
        return ResponseEntity.status(HttpStatus.CREATED).body(result);
    }

    @GetMapping("/rentals")
    public List<RentalView> myRentals(@AuthenticationPrincipal AuthPrincipal principal) {
        return rentalService.myRentals(principal.userId());
    }

    @GetMapping("/rentals/{id}")
    public RentalView get(@AuthenticationPrincipal AuthPrincipal principal, @PathVariable UUID id) {
        return rentalService.getRental(principal.userId(), id);
    }

    @PostMapping("/rentals/{id}/cancel")
    public RentalView cancel(@AuthenticationPrincipal AuthPrincipal principal, @PathVariable UUID id) {
        return rentalService.cancel(principal.userId(), id);
    }

    @PostMapping("/rentals/{id}/deposit-checkout")
    public DepositCheckoutResult depositCheckout(@AuthenticationPrincipal AuthPrincipal principal,
                                                 @PathVariable UUID id) {
        return rentalService.createDepositCheckout(principal.userId(), id);
    }

    @GetMapping("/lender/rentals")
    @PreAuthorize("hasRole('LENDER')")
    public List<RentalView> lenderRentals(@AuthenticationPrincipal AuthPrincipal principal) {
        return rentalService.lenderRentals(principal.userId());
    }

    @PatchMapping("/lender/rentals/{id}/handover")
    @PreAuthorize("hasRole('LENDER')")
    public RentalView handover(@AuthenticationPrincipal AuthPrincipal principal, @PathVariable UUID id) {
        return rentalService.handover(principal.userId(), id);
    }

    @PatchMapping("/lender/rentals/{id}/return")
    @PreAuthorize("hasRole('LENDER')")
    public RentalView returnItem(@AuthenticationPrincipal AuthPrincipal principal,
                                 @PathVariable UUID id,
                                 @Valid @RequestBody ReturnRequest request) {
        return rentalService.returnItem(principal.userId(), id,
                Boolean.TRUE.equals(request.damaged()), request.damageDescription());
    }

    public record CreateRentalRequest(
            @NotNull UUID itemId,
            @NotNull LocalDate startDate,
            @NotNull LocalDate endDate) {
    }

    public record ReturnRequest(Boolean damaged, String damageDescription) {
    }
}
