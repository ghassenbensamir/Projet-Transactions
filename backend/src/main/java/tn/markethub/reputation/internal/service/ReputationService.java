package tn.markethub.reputation.internal.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.markethub.reputation.internal.domain.CompletedTransactionEntity;
import tn.markethub.reputation.internal.domain.CompletedTransactionRepository;
import tn.markethub.reputation.internal.domain.ReviewEntity;
import tn.markethub.reputation.internal.domain.ReviewRepository;
import tn.markethub.reputation.internal.service.ReputationModels.ReviewSummary;
import tn.markethub.reputation.internal.service.ReputationModels.ReviewView;
import tn.markethub.shared.ApiException;
import tn.markethub.shared.OrderCompletedEvent;
import tn.markethub.shared.PlatformSettings;
import tn.markethub.shared.RentalCompletedEvent;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.UUID;

@Service
public class ReputationService {

    private static final Logger log = LoggerFactory.getLogger(ReputationService.class);
    private static final String KIND_ORDER = "ORDER";
    private static final String KIND_RENTAL = "RENTAL";

    private final CompletedTransactionRepository completedRepository;
    private final ReviewRepository reviewRepository;
    private final PlatformSettings platformSettings;

    public ReputationService(CompletedTransactionRepository completedRepository,
                             ReviewRepository reviewRepository,
                             PlatformSettings platformSettings) {
        this.completedRepository = completedRepository;
        this.reviewRepository = reviewRepository;
        this.platformSettings = platformSettings;
    }

    @EventListener
    public void onOrderCompleted(OrderCompletedEvent event) {
        if (event.sellerId() == null) {
            return;
        }
        registerCompleted(KIND_ORDER, event.orderId(), event.buyerId(), event.sellerId(),
                event.productId(), null);
    }

    @EventListener
    public void onRentalCompleted(RentalCompletedEvent event) {
        registerCompleted(KIND_RENTAL, event.rentalId(), event.renterId(), event.lenderId(),
                null, event.itemId());
    }

    private void registerCompleted(String kind, UUID referenceId, UUID actorA, UUID actorB,
                                   UUID productId, UUID rentalItemId) {
        if (completedRepository.findByKindAndReferenceId(kind, referenceId).isPresent()) {
            return;
        }
        completedRepository.save(new CompletedTransactionEntity(
                UUID.randomUUID(), kind, referenceId, actorA, actorB, productId, rentalItemId));
        log.debug("Registered completed {} transaction {}", kind, referenceId);
    }

    @Transactional
    public ReviewView createReview(UUID authorId, String kind, UUID referenceId, int rating, String comment) {
        if (kind == null || (!kind.equals(KIND_ORDER) && !kind.equals(KIND_RENTAL))) {
            throw ApiException.badRequest("kind must be ORDER or RENTAL");
        }
        if (referenceId == null) {
            throw ApiException.badRequest("referenceId is required");
        }
        if (rating < 1 || rating > 5) {
            throw ApiException.badRequest("rating must be between 1 and 5");
        }
        CompletedTransactionEntity transaction = completedRepository
                .findByKindAndReferenceId(kind, referenceId)
                .orElseThrow(() -> ApiException.conflict("You can only review a completed transaction"));
        if (!transaction.getActorAId().equals(authorId) && !transaction.getActorBId().equals(authorId)) {
            throw ApiException.forbidden("You did not take part in this transaction");
        }
        UUID target = transaction.getActorAId().equals(authorId)
                ? transaction.getActorBId() : transaction.getActorAId();
        if (kind.equals(KIND_ORDER)) {
            if (reviewRepository.existsByAuthorIdAndOrderId(authorId, referenceId)) {
                throw ApiException.conflict("You already reviewed this order");
            }
            ReviewEntity saved = reviewRepository.save(new ReviewEntity(
                    UUID.randomUUID(), authorId, target, referenceId, null,
                    transaction.getProductId(), null, rating, comment));
            return toView(saved);
        } else {
            if (reviewRepository.existsByAuthorIdAndRentalId(authorId, referenceId)) {
                throw ApiException.conflict("You already reviewed this rental");
            }
            ReviewEntity saved = reviewRepository.save(new ReviewEntity(
                    UUID.randomUUID(), authorId, target, null, referenceId,
                    null, transaction.getRentalItemId(), rating, comment));
            return toView(saved);
        }
    }

    @Transactional(readOnly = true)
    public ReviewSummary reviewsForUser(UUID targetUserId) {
        return summarize(reviewRepository.findByTargetUserIdOrderByCreatedAtDesc(targetUserId));
    }

    @Transactional(readOnly = true)
    public ReviewSummary reviewsForProduct(UUID productId) {
        return summarize(reviewRepository.findByProductIdOrderByCreatedAtDesc(productId));
    }

    @Transactional(readOnly = true)
    public ReviewSummary reviewsForRentalItem(UUID itemId) {
        return summarize(reviewRepository.findByRentalItemIdOrderByCreatedAtDesc(itemId));
    }

    private ReviewSummary summarize(List<ReviewEntity> reviews) {
        List<ReviewView> views = reviews.stream().map(this::toView).toList();
        long count = reviews.size();
        double sum = reviews.stream().mapToInt(ReviewEntity::getRating).sum();
        double average = count == 0 ? 0 : sum / count;
        int c = platformSettings.getInt(PlatformSettings.REVIEW_BAYESIAN_C, 5);
        BigDecimal m = platformSettings.getDecimal(
                PlatformSettings.REVIEW_BAYESIAN_M, new BigDecimal("3.5"));
        double bayesian = count == 0 && c == 0 ? 0
                : (c * m.doubleValue() + sum) / (c + count);
        return new ReviewSummary(views, count,
                round(average), round(bayesian));
    }

    private double round(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }

    private ReviewView toView(ReviewEntity r) {
        return new ReviewView(r.getId(), r.getAuthorId(), r.getTargetUserId(), r.getOrderId(),
                r.getRentalId(), r.getProductId(), r.getRentalItemId(), r.getRating(),
                r.getComment(), r.getCreatedAt());
    }
}
