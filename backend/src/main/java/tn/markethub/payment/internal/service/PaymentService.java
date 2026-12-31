package tn.markethub.payment.internal.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.markethub.payment.PaymentFacade;
import tn.markethub.payment.StripeGateway;
import tn.markethub.payment.internal.domain.LedgerEntryEntity;
import tn.markethub.payment.internal.domain.LedgerEntryRepository;
import tn.markethub.payment.internal.domain.PaymentEntity;
import tn.markethub.payment.internal.domain.PaymentRepository;
import tn.markethub.payment.internal.domain.PaymentStateMachine;
import tn.markethub.payment.internal.domain.PaymentStatus;
import tn.markethub.payment.internal.service.PaymentModels.PaymentView;
import tn.markethub.shared.ApiException;
import tn.markethub.shared.PaymentKind;
import tn.markethub.shared.PaymentRefundedEvent;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class PaymentService implements PaymentFacade {

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);

    private final PaymentRepository paymentRepository;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final StripeGateway stripeGateway;
    private final ApplicationEventPublisher eventPublisher;
    private final PaymentStateMachine stateMachine = new PaymentStateMachine();
    private final String frontendBaseUrl;

    public PaymentService(PaymentRepository paymentRepository,
                          LedgerEntryRepository ledgerEntryRepository,
                          StripeGateway stripeGateway,
                          ApplicationEventPublisher eventPublisher,
                          @Value("${app.payments.frontend-base-url:http://localhost:4200}") String frontendBaseUrl) {
        this.paymentRepository = paymentRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.stripeGateway = stripeGateway;
        this.eventPublisher = eventPublisher;
        this.frontendBaseUrl = frontendBaseUrl.endsWith("/")
                ? frontendBaseUrl.substring(0, frontendBaseUrl.length() - 1)
                : frontendBaseUrl;
    }

    @Override
    @Transactional
    public CheckoutResult createCheckout(CheckoutCommand command) {
        if (command == null || command.kind() == null || command.referenceId() == null) {
            throw ApiException.badRequest("Invalid checkout command");
        }
        if (command.amountCents() <= 0) {
            throw ApiException.badRequest("The payment amount must be positive");
        }
        UUID orderId = command.kind() == PaymentKind.ORDER ? command.referenceId() : null;
        UUID rentalId = command.kind() == PaymentKind.ORDER ? null : command.referenceId();
        PaymentEntity payment = new PaymentEntity(
                UUID.randomUUID(), command.kind(), orderId, rentalId, command.amountCents(), "EUR");
        paymentRepository.saveAndFlush(payment);
        String kind = command.kind().name().toLowerCase();
        String successUrl = frontendBaseUrl + "/checkout/success?kind=" + kind + "&reference=" + command.referenceId();
        String cancelUrl = frontendBaseUrl + "/checkout/cancel?kind=" + kind + "&reference=" + command.referenceId();
        Map<String, String> metadata = Map.of(
                "paymentId", payment.getId().toString(),
                "kind", command.kind().name(),
                "referenceId", command.referenceId().toString());
        boolean manualCapture = command.kind() == PaymentKind.DEPOSIT || command.manualCapture();
        // The key includes the business reference (order or rental id) and the payment row id, so a
        // duplicate submission of the same checkout is idempotent while a deliberate retry after an
        // expired session (new payment row) can create a fresh session.
        String idempotencyKey = kind + "-" + command.referenceId() + "-" + payment.getId();
        StripeGateway.CreatedSession session = stripeGateway.createCheckout(
                new StripeGateway.CheckoutParams(
                        payment.getId(), command.kind(), command.referenceId(), command.amountCents(),
                        command.description(), manualCapture, successUrl, cancelUrl, idempotencyKey, metadata));
        payment.setStripeSessionId(session.sessionId());
        payment.setStripePaymentIntentId(session.paymentIntentId());
        payment.setStatus(stateMachine.transition(payment.getStatus(), PaymentStatus.PENDING));
        paymentRepository.saveAndFlush(payment);
        return new CheckoutResult(payment.getId(), session.checkoutUrl());
    }

    @Override
    @Transactional
    public void refund(UUID paymentId, Long amountCents) {
        PaymentEntity payment = require(paymentId);
        if (payment.getStatus() != PaymentStatus.SUCCEEDED) {
            throw ApiException.conflict("Only a successful payment can be refunded");
        }
        long amount = amountCents == null ? payment.getAmountCents() : amountCents;
        if (amount != payment.getAmountCents()) {
            throw ApiException.badRequest("Partial refunds are not supported in this MVP");
        }
        if (payment.getStripePaymentIntentId() == null) {
            throw ApiException.conflict("This payment has no Stripe payment intent");
        }
        boolean alreadyRefunded = ledgerEntryRepository.findByPaymentId(paymentId).stream()
                .anyMatch(e -> "REFUND_REVERSAL".equals(e.getReason()));
        if (alreadyRefunded) {
            throw ApiException.conflict("This payment was already refunded");
        }
        stripeGateway.refund(payment.getStripePaymentIntentId(), amount);
        List<LedgerEntryEntity> entries = ledgerEntryRepository.findByPaymentId(paymentId);
        for (LedgerEntryEntity entry : entries) {
            ledgerEntryRepository.save(new LedgerEntryEntity(
                    UUID.randomUUID(), paymentId, entry.getAccount(), -entry.getAmountCents(), "REFUND_REVERSAL"));
        }
        payment.setStatus(stateMachine.transition(payment.getStatus(), PaymentStatus.REFUNDED));
        eventPublisher.publishEvent(new PaymentRefundedEvent(
                payment.getId(), payment.getKind(), payment.referenceId(), amount));
    }

    @Override
    @Transactional
    public void releaseDeposit(UUID paymentId) {
        PaymentEntity payment = require(paymentId);
        if (payment.getKind() != PaymentKind.DEPOSIT) {
            throw ApiException.badRequest("This payment is not a deposit");
        }
        if (payment.getStatus() == PaymentStatus.RELEASED || payment.getStatus() == PaymentStatus.CAPTURED) {
            return;
        }
        if (payment.getStatus() == PaymentStatus.AUTHORIZED) {
            if (payment.getStripePaymentIntentId() == null) {
                throw ApiException.conflict("The deposit has no Stripe payment intent");
            }
            stripeGateway.cancelPaymentIntent(payment.getStripePaymentIntentId());
            payment.setStatus(stateMachine.transition(payment.getStatus(), PaymentStatus.RELEASED));
            log.info("Released deposit authorization for payment {}", paymentId);
            return;
        }
        if (payment.getStatus() == PaymentStatus.CREATED || payment.getStatus() == PaymentStatus.PENDING) {
            payment.setStatus(stateMachine.transition(payment.getStatus(), PaymentStatus.CANCELLED));
            return;
        }
        throw ApiException.conflict("The deposit cannot be released in status " + payment.getStatus());
    }

    @Override
    @Transactional
    public void captureDeposit(UUID paymentId, UUID lenderId, long amountCents) {
        PaymentEntity payment = require(paymentId);
        if (payment.getKind() != PaymentKind.DEPOSIT) {
            throw ApiException.badRequest("This payment is not a deposit");
        }
        if (payment.getStatus() != PaymentStatus.AUTHORIZED) {
            throw ApiException.conflict("Only an authorized deposit can be captured");
        }
        if (amountCents <= 0 || amountCents > payment.getAmountCents()) {
            throw ApiException.badRequest("Invalid capture amount");
        }
        if (payment.getStripePaymentIntentId() == null) {
            throw ApiException.conflict("The deposit has no Stripe payment intent");
        }
        stripeGateway.capturePaymentIntent(payment.getStripePaymentIntentId(), amountCents);
        payment.setStatus(stateMachine.transition(payment.getStatus(), PaymentStatus.CAPTURED));
        ledgerEntryRepository.save(new LedgerEntryEntity(
                UUID.randomUUID(), paymentId, "LENDER:" + lenderId, amountCents, "DEPOSIT_CAPTURE"));
        log.info("Captured {} cents of deposit payment {}", amountCents, paymentId);
    }

    @Transactional
    public void cancelPendingOrderPayments(UUID orderId) {
        List<PaymentEntity> pending = paymentRepository.findByKindAndOrderIdAndStatusIn(
                PaymentKind.ORDER, orderId, List.of(PaymentStatus.CREATED, PaymentStatus.PENDING));
        for (PaymentEntity payment : pending) {
            payment.setStatus(stateMachine.transition(payment.getStatus(), PaymentStatus.CANCELLED));
        }
    }

    @Transactional
    public void cancelPendingRentalPayments(UUID rentalId) {
        List<PaymentEntity> pending = paymentRepository.findByKindInAndRentalIdAndStatusIn(
                List.of(PaymentKind.RENT, PaymentKind.DEPOSIT), rentalId,
                List.of(PaymentStatus.CREATED, PaymentStatus.PENDING));
        for (PaymentEntity payment : pending) {
            payment.setStatus(stateMachine.transition(payment.getStatus(), PaymentStatus.CANCELLED));
        }
    }

    @Transactional(readOnly = true)
    public PaymentView view(UUID paymentId) {
        PaymentEntity p = require(paymentId);
        return new PaymentView(p.getId(), p.getKind().name(), p.referenceId(), p.getStatus().name(),
                p.getAmountCents(), p.getCurrency(), p.getStripeSessionId(),
                p.getStripePaymentIntentId(), p.getCreatedAt());
    }

    private PaymentEntity require(UUID paymentId) {
        return paymentRepository.findById(paymentId)
                .orElseThrow(() -> ApiException.notFound("Payment not found"));
    }
}
