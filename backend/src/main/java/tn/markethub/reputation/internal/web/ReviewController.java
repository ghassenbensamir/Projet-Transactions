package tn.markethub.reputation.internal.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.markethub.reputation.internal.service.ReputationModels.ReviewSummary;
import tn.markethub.reputation.internal.service.ReputationModels.ReviewView;
import tn.markethub.reputation.internal.service.ReputationService;
import tn.markethub.shared.AuthPrincipal;

import java.util.UUID;

@RestController
@RequestMapping("/api")
public class ReviewController {

    private final ReputationService reputationService;

    public ReviewController(ReputationService reputationService) {
        this.reputationService = reputationService;
    }

    @PostMapping("/reviews")
    public ResponseEntity<ReviewView> create(@AuthenticationPrincipal AuthPrincipal principal,
                                             @Valid @RequestBody ReviewRequest request) {
        reputationService.createReview(principal.userId(), request.kind(), request.referenceId(),
                request.rating(), request.comment());
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @GetMapping("/users/{id}/reviews")
    public ReviewSummary userReviews(@PathVariable UUID id) {
        return reputationService.reviewsForUser(id);
    }

    @GetMapping("/products/{id}/reviews")
    public ReviewSummary productReviews(@PathVariable UUID id) {
        return reputationService.reviewsForProduct(id);
    }

    @GetMapping("/rental-items/{id}/reviews")
    public ReviewSummary rentalItemReviews(@PathVariable UUID id) {
        return reputationService.reviewsForRentalItem(id);
    }

    public record ReviewRequest(
            @NotBlank String kind,
            @NotNull UUID referenceId,
            @NotNull @Min(1) @Max(5) Integer rating,
            @Size(max = 2000) String comment) {
    }
}
