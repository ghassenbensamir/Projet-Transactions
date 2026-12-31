package tn.markethub.payment.internal.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.stripe.exception.SignatureVerificationException;
import com.stripe.model.Event;
import com.stripe.net.Webhook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.markethub.payment.internal.domain.PaymentEntity;
import tn.markethub.payment.internal.domain.PaymentRepository;
import tn.markethub.payment.internal.domain.PaymentStateMachine;
import tn.markethub.payment.internal.domain.PaymentStatus;
import tn.markethub.payment.internal.domain.ProcessedStripeEventRepository;
import tn.markethub.shared.ApiException;
import tn.markethub.shared.DepositAuthorizedEvent;
import tn.markethub.shared.PaymentFailedEvent;
import tn.markethub.shared.PaymentFailureReason;
import tn.markethub.shared.PaymentKind;
import tn.markethub.shared.PaymentSucceededEvent;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

/**
 * Verifies the Stripe signature over the raw request body, claims the event id in an idempotent insert,
 * then applies the event. Unknown events are acknowledged and ignored.
 */
@Service
public class StripeWebhookService {

    private static final Logger log = LoggerFactory.getLogger(StripeWebhookService.class);

    private final PaymentRepository paymentRepository;
    private final ProcessedStripeEventRepository processedEventRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final ObjectMapper objectMapper;
    private final Clock clock;
    private final String webhookSecret;
    private final PaymentStateMachine stateMachine = new PaymentStateMachine();

    public StripeWebhookService(PaymentRepository paymentRepository,
                                ProcessedStripeEventRepository processedEventRepository,
                                ApplicationEventPublisher eventPublisher,
                                ObjectMapper objectMapper,
                                Clock clock,
                                @Value("${app.payments.stripe-webhook-secret:}") String webhookSecret) {
        this.paymentRepository = paymentRepository;
        this.processedEventRepository = processedEventRepository;
        this.eventPublisher = eventPublisher;
        this.objectMapper = objectMapper;
        this.clock = clock;
        this.webhookSecret = webhookSecret;
    }

    @Transactional
    public boolean handle(String payload, String signatureHeader) {
        if (webhookSecret == null || webhookSecret.isBlank()) {
            throw ApiException.serviceUnavailable("Stripe webhook secret is not configured");
        }
        if (payload == null || signatureHeader == null || signatureHeader.isBlank()) {
            throw ApiException.badRequest("Missing Stripe webhook signature");
        }
        Event event;
        try {
            event = Webhook.constructEvent(payload, signatureHeader, webhookSecret);
        } catch (SignatureVerificationException ex) {
            throw new ApiException(org.springframework.http.HttpStatus.BAD_REQUEST,
                    "Invalid Stripe webhook signature", ex);
        } catch (Exception ex) {
            throw new ApiException(org.springframework.http.HttpStatus.BAD_REQUEST,
                    "Invalid Stripe webhook payload", ex);
        }
        int inserted = processedEventRepository.insertIfAbsent(
                event.getId(), event.getType(), Instant.now(clock));
        if (inserted == 0) {
            log.info("Duplicate Stripe event {} ignored", event.getId());
            return false;
        }
        JsonNode root;
        try {
            root = objectMapper.readTree(payload);
        } catch (Exception ex) {
            throw new IllegalStateException("Stripe webhook payload is not valid JSON", ex);
        }
        JsonNode data = root.path("data").path("object");
        switch (event.getType()) {
            case "checkout.session.completed" -> handleCheckoutCompleted(data);
            case "checkout.session.expired" -> handleCheckoutExpired(data);
            case "payment_intent.amount_capturable_updated" -> handleAmountCapturable(data);
            case "payment_intent.payment_failed" -> handlePaymentFailed(data);
            default -> log.debug("Unhandled Stripe event type {}", event.getType());
        }
        return true;
    }

    private void handleCheckoutCompleted(JsonNode session) {
        PaymentEntity payment = resolveSessionPayment(session);
        if (payment == null) {
            log.warn("checkout.session.completed for unknown payment, session {}", text(session, "id"));
            return;
        }
        String paymentIntent = text(session, "payment_intent");
        if (paymentIntent != null) {
            payment.setStripePaymentIntentId(paymentIntent);
        }
        PaymentStatus current = payment.getStatus();
        if (current == PaymentStatus.CREATED) {
            payment.setStatus(stateMachine.transition(current, PaymentStatus.PENDING));
            current = PaymentStatus.PENDING;
        }
        if (current != PaymentStatus.PENDING) {
            log.info("checkout.session.completed ignored for payment {} in status {}", payment.getId(), current);
            return;
        }
        if (payment.getKind() == PaymentKind.DEPOSIT) {
            payment.setStatus(stateMachine.transition(current, PaymentStatus.AUTHORIZED));
            eventPublisher.publishEvent(new DepositAuthorizedEvent(
                    payment.getId(), payment.getRentalId(), payment.getAmountCents()));
        } else {
            payment.setStatus(stateMachine.transition(current, PaymentStatus.SUCCEEDED));
            eventPublisher.publishEvent(new PaymentSucceededEvent(
                    payment.getId(), payment.getKind(), payment.referenceId(),
                    payment.getAmountCents(), payment.getStripePaymentIntentId()));
        }
    }

    private void handleAmountCapturable(JsonNode paymentIntent) {
        PaymentEntity payment = resolvePaymentIntentPayment(paymentIntent);
        if (payment == null || payment.getKind() != PaymentKind.DEPOSIT) {
            log.warn("amount_capturable_updated for unknown deposit, intent {}", text(paymentIntent, "id"));
            return;
        }
        String intentId = text(paymentIntent, "id");
        if (intentId != null) {
            payment.setStripePaymentIntentId(intentId);
        }
        PaymentStatus current = payment.getStatus();
        if (current == PaymentStatus.CREATED) {
            payment.setStatus(stateMachine.transition(current, PaymentStatus.PENDING));
            current = PaymentStatus.PENDING;
        }
        if (current == PaymentStatus.PENDING) {
            payment.setStatus(stateMachine.transition(current, PaymentStatus.AUTHORIZED));
            eventPublisher.publishEvent(new DepositAuthorizedEvent(
                    payment.getId(), payment.getRentalId(), payment.getAmountCents()));
        }
    }

    private void handleCheckoutExpired(JsonNode session) {
        PaymentEntity payment = resolveSessionPayment(session);
        if (payment == null) {
            return;
        }
        PaymentStatus current = payment.getStatus();
        if (current == PaymentStatus.CREATED || current == PaymentStatus.PENDING) {
            payment.setStatus(stateMachine.transition(current, PaymentStatus.CANCELLED));
            eventPublisher.publishEvent(new PaymentFailedEvent(
                    payment.getId(), payment.getKind(), payment.referenceId(), PaymentFailureReason.CANCELLED));
        }
    }

    private void handlePaymentFailed(JsonNode paymentIntent) {
        PaymentEntity payment = resolvePaymentIntentPayment(paymentIntent);
        if (payment == null) {
            log.warn("payment_intent.payment_failed for unknown intent {}", text(paymentIntent, "id"));
            return;
        }
        PaymentStatus current = payment.getStatus();
        if (current == PaymentStatus.CREATED || current == PaymentStatus.PENDING) {
            payment.setStatus(stateMachine.transition(current, PaymentStatus.FAILED));
            eventPublisher.publishEvent(new PaymentFailedEvent(
                    payment.getId(), payment.getKind(), payment.referenceId(), PaymentFailureReason.FAILED));
        }
    }

    private PaymentEntity resolveSessionPayment(JsonNode session) {
        String paymentId = text(session.path("metadata"), "paymentId");
        if (paymentId != null) {
            try {
                return paymentRepository.findById(UUID.fromString(paymentId)).orElse(null);
            } catch (IllegalArgumentException ignored) {
                // fall through to session lookup
            }
        }
        String sessionId = text(session, "id");
        return sessionId == null ? null : paymentRepository.findByStripeSessionId(sessionId).orElse(null);
    }

    private PaymentEntity resolvePaymentIntentPayment(JsonNode paymentIntent) {
        String paymentId = text(paymentIntent.path("metadata"), "paymentId");
        if (paymentId != null) {
            try {
                return paymentRepository.findById(UUID.fromString(paymentId)).orElse(null);
            } catch (IllegalArgumentException ignored) {
                // fall through to intent lookup
            }
        }
        String intentId = text(paymentIntent, "id");
        return intentId == null ? null
                : paymentRepository.findByStripePaymentIntentId(intentId).orElse(null);
    }

    private String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull() || value.isMissingNode()) {
            return null;
        }
        String text = value.asText();
        return text == null || text.isBlank() ? null : text;
    }
}

