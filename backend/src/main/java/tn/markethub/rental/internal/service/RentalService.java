package tn.markethub.rental.internal.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.markethub.catalog.CatalogFacade;
import tn.markethub.contract.ContractFacade;
import tn.markethub.payment.PaymentFacade;
import tn.markethub.rental.RentalAdminService;
import tn.markethub.rental.internal.domain.DepositStatus;
import tn.markethub.rental.internal.domain.RentalDisputeEntity;
import tn.markethub.rental.internal.domain.RentalDisputeRepository;
import tn.markethub.rental.internal.domain.RentalEntity;
import tn.markethub.rental.internal.domain.RentalRepository;
import tn.markethub.rental.internal.domain.RentalStateMachine;
import tn.markethub.rental.internal.domain.RentalStatus;
import tn.markethub.rental.internal.service.RentalModels.CreateRentalResult;
import tn.markethub.rental.internal.service.RentalModels.DateRange;
import tn.markethub.rental.internal.service.RentalModels.DepositCheckoutResult;
import tn.markethub.rental.internal.service.RentalModels.RentalView;
import tn.markethub.shared.ApiException;
import tn.markethub.shared.DepositAuthorizedEvent;
import tn.markethub.shared.PaymentFailedEvent;
import tn.markethub.shared.PaymentFailureReason;
import tn.markethub.shared.PaymentKind;
import tn.markethub.shared.PaymentSucceededEvent;
import tn.markethub.shared.PlatformSettings;
import tn.markethub.shared.RentalCancelledEvent;
import tn.markethub.shared.RentalCompletedEvent;
import tn.markethub.shared.RentalPaidEvent;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

@Service
public class RentalService implements RentalAdminService {

    private static final Logger log = LoggerFactory.getLogger(RentalService.class);
    private static final List<RentalStatus> BLOCKING_STATUSES =
            List.of(RentalStatus.PENDING_PAYMENT, RentalStatus.CONFIRMED, RentalStatus.ACTIVE);

    private final RentalRepository rentalRepository;
    private final RentalDisputeRepository disputeRepository;
    private final CatalogFacade catalogFacade;
    private final PaymentFacade paymentFacade;
    private final ContractFacade contractFacade;
    private final PlatformSettings platformSettings;
    private final ApplicationEventPublisher eventPublisher;
    private final RentalStateMachine stateMachine = new RentalStateMachine();
    private final Clock clock;
    private final long maxDays;
    private final Duration paymentExpiry;

    public RentalService(RentalRepository rentalRepository,
                         RentalDisputeRepository disputeRepository,
                         CatalogFacade catalogFacade,
                         PaymentFacade paymentFacade,
                         ContractFacade contractFacade,
                         PlatformSettings platformSettings,
                         ApplicationEventPublisher eventPublisher,
                         Clock clock,
                         @Value("${app.rental.max-days:7}") long maxDays,
                         @Value("${app.rental.payment-expiry-minutes:30}") long paymentExpiryMinutes) {
        this.rentalRepository = rentalRepository;
        this.disputeRepository = disputeRepository;
        this.catalogFacade = catalogFacade;
        this.paymentFacade = paymentFacade;
        this.contractFacade = contractFacade;
        this.platformSettings = platformSettings;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
        this.maxDays = maxDays;
        this.paymentExpiry = Duration.ofMinutes(paymentExpiryMinutes);
    }

    @Transactional(readOnly = true)
    public List<DateRange> availability(UUID itemId, LocalDate from, LocalDate to) {
        catalogFacade.getRentalItem(itemId);
        if (from == null || to == null) {
            throw ApiException.badRequest("from and to are required");
        }
        if (to.isBefore(from)) {
            throw ApiException.badRequest("'to' must not be before 'from'");
        }
        return rentalRepository.findOverlapping(itemId, from, to, BLOCKING_STATUSES).stream()
                .map(r -> new DateRange(r.getStartDate(), r.getEndDate(), r.getStatus().name()))
                .toList();
    }

    @Transactional
    public CreateRentalResult createRental(UUID renterId, UUID itemId, LocalDate startDate, LocalDate endDate) {
        if (itemId == null || startDate == null || endDate == null) {
            throw ApiException.badRequest("itemId, startDate and endDate are required");
        }
        LocalDate today = LocalDate.now(clock);
        if (startDate.isBefore(today)) {
            throw ApiException.badRequest("The rental cannot start in the past");
        }
        if (endDate.isBefore(startDate)) {
            throw ApiException.badRequest("The end date must be after the start date");
        }
        long days = ChronoUnit.DAYS.between(startDate, endDate) + 1;
        if (days > maxDays) {
            throw ApiException.badRequest("A rental cannot exceed " + maxDays + " days");
        }
        CatalogFacade.RentalItemInfo item = catalogFacade.getRentalItem(itemId);
        if (!"ACTIVE".equals(item.status())) {
            throw ApiException.conflict("This item is not available for rent");
        }
        if (item.ownerId().equals(renterId)) {
            throw ApiException.badRequest("You cannot rent your own item");
        }
        BigDecimal commissionRate = platformSettings.getDecimal(
                PlatformSettings.RENTAL_COMMISSION_RATE, new BigDecimal("0.10"));
        BigDecimal serviceFeeRate = platformSettings.getDecimal(
                PlatformSettings.RENTAL_SERVICE_FEE_RATE, new BigDecimal("0.05"));
        long rent = Math.multiplyExact(item.dailyPriceCents(), days);
        long platformFee = percent(rent, serviceFeeRate);
        long commission = percent(rent, commissionRate);
        long deposit = item.depositCents();
        UUID rentalId = UUID.randomUUID();
        DepositStatus initialDeposit = deposit > 0 ? DepositStatus.PENDING : DepositStatus.RELEASED;
        RentalEntity rental = new RentalEntity(
                rentalId, itemId, renterId, item.ownerId(), startDate, endDate,
                RentalStatus.PENDING_PAYMENT, rent, deposit, platformFee, commission, initialDeposit);
        try {
            rentalRepository.saveAndFlush(rental);
        } catch (DataIntegrityViolationException ex) {
            throw ApiException.conflict("These dates are no longer available for this item");
        }
        PaymentFacade.CheckoutResult rentCheckout = paymentFacade.createCheckout(
                new PaymentFacade.CheckoutCommand(
                        PaymentKind.RENT, rentalId, rent + platformFee,
                        "MarketHub rental " + rentalId, false));
        rental.setRentPaymentId(rentCheckout.paymentId());
        String depositCheckoutUrl = null;
        if (deposit > 0) {
            PaymentFacade.CheckoutResult depositCheckout = paymentFacade.createCheckout(
                    new PaymentFacade.CheckoutCommand(
                            PaymentKind.DEPOSIT, rentalId, deposit,
                            "MarketHub deposit " + rentalId, true));
            rental.setDepositPaymentId(depositCheckout.paymentId());
            rental.setDepositCheckoutUrl(depositCheckout.checkoutUrl());
            depositCheckoutUrl = depositCheckout.checkoutUrl();
        }
        return new CreateRentalResult(rentalId, rental.getStatus().name(), rent, platformFee,
                commission, deposit, rentCheckout.checkoutUrl(), depositCheckoutUrl);
    }

    @Transactional(readOnly = true)
    public List<RentalView> myRentals(UUID renterId) {
        return rentalRepository.findByRenterIdOrderByCreatedAtDesc(renterId).stream()
                .map(this::toView)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<RentalView> lenderRentals(UUID lenderId) {
        return rentalRepository.findByLenderIdOrderByCreatedAtDesc(lenderId).stream()
                .map(this::toView)
                .toList();
    }

    @Transactional
    public DepositCheckoutResult createDepositCheckout(UUID renterId, UUID rentalId) {
        RentalEntity rental = requireRental(rentalId);
        if (!rental.getRenterId().equals(renterId)) {
            throw ApiException.forbidden("This rental belongs to another user");
        }
        if (rental.getDepositCents() <= 0) {
            throw ApiException.badRequest("This rental has no deposit");
        }
        if (rental.getDepositStatus() == DepositStatus.AUTHORIZED
                || rental.getDepositStatus() == DepositStatus.CAPTURED
                || rental.getDepositStatus() == DepositStatus.RELEASED) {
            throw ApiException.conflict("The deposit is already settled");
        }
        if (rental.getStatus() != RentalStatus.PENDING_PAYMENT
                && rental.getStatus() != RentalStatus.CONFIRMED) {
            throw ApiException.conflict("The deposit can no longer be paid for this rental");
        }
        if (rental.getDepositStatus() == DepositStatus.PENDING
                && rental.getDepositCheckoutUrl() != null) {
            return new DepositCheckoutResult(rental.getDepositCheckoutUrl());
        }
        PaymentFacade.CheckoutResult checkout = paymentFacade.createCheckout(
                new PaymentFacade.CheckoutCommand(
                        PaymentKind.DEPOSIT, rentalId, rental.getDepositCents(),
                        "MarketHub deposit " + rentalId, true));
        rental.setDepositPaymentId(checkout.paymentId());
        rental.setDepositCheckoutUrl(checkout.checkoutUrl());
        rental.setDepositStatus(DepositStatus.PENDING);
        return new DepositCheckoutResult(checkout.checkoutUrl());
    }

    @Transactional(readOnly = true)
    public RentalView getRental(UUID userId, UUID rentalId) {
        RentalEntity rental = requireRental(rentalId);
        if (!rental.getRenterId().equals(userId) && !rental.getLenderId().equals(userId)) {
            throw ApiException.forbidden("This rental belongs to other users");
        }
        return toView(rental);
    }

    @Transactional
    public RentalView cancel(UUID renterId, UUID rentalId) {
        RentalEntity rental = requireRental(rentalId);
        if (!rental.getRenterId().equals(renterId)) {
            throw ApiException.forbidden("This rental belongs to another user");
        }
        if (rental.getStatus() == RentalStatus.CANCELLED) {
            return toView(rental);
        }
        transition(rental, RentalStatus.CANCELLED);
        releaseDeposit(rental);
        eventPublisher.publishEvent(new RentalCancelledEvent(rentalId));
        return toView(rental);
    }

    @Transactional
    public RentalView handover(UUID lenderId, UUID rentalId) {
        RentalEntity rental = requireLender(lenderId, rentalId);
        if (rental.getStatus() != RentalStatus.CONFIRMED) {
            throw ApiException.conflict("The item can only be handed over once the rental is confirmed");
        }
        if (rental.getDepositStatus() != DepositStatus.AUTHORIZED
                && rental.getDepositStatus() != DepositStatus.RELEASED) {
            throw ApiException.conflict("The deposit must be authorized before the handover");
        }
        transition(rental, RentalStatus.ACTIVE);
        return toView(rental);
    }

    @Transactional
    public RentalView returnItem(UUID lenderId, UUID rentalId, boolean damaged, String damageDescription) {
        RentalEntity rental = requireLender(lenderId, rentalId);
        transition(rental, RentalStatus.RETURNED);
        if (damaged) {
            transition(rental, RentalStatus.DISPUTED);
            RentalDisputeEntity dispute = new RentalDisputeEntity(
                    UUID.randomUUID(), rentalId, lenderId,
                    damageDescription == null || damageDescription.isBlank()
                            ? "Damaged item reported at return" : damageDescription);
            disputeRepository.save(dispute);
        } else {
            transition(rental, RentalStatus.COMPLETED);
            releaseDeposit(rental);
            eventPublisher.publishEvent(new RentalCompletedEvent(
                    rentalId, rental.getRenterId(), rental.getLenderId(), rental.getItemId()));
        }
        return toView(rental);
    }

    @Transactional
    public void handleRentPaid(PaymentSucceededEvent event) {
        RentalEntity rental = rentalRepository.findById(event.referenceId()).orElse(null);
        if (rental == null) {
            log.warn("Rent payment {} for unknown rental {}", event.paymentId(), event.referenceId());
            return;
        }
        if (rental.getStatus() != RentalStatus.PENDING_PAYMENT) {
            log.warn("Rent payment {} succeeded but rental {} is already {}",
                    event.paymentId(), rental.getId(), rental.getStatus());
            return;
        }
        rental.setRentPaymentId(event.paymentId());
        transition(rental, RentalStatus.CONFIRMED);
        CatalogFacade.RentalItemInfo item = catalogFacade.getRentalItem(rental.getItemId());
        ContractFacade.ContractInfo contract = contractFacade.createForRental(
                new ContractFacade.GenerateContractCommand(
                        rental.getId(), rental.getRenterId(), rental.getLenderId(), item.title(),
                        rental.getStartDate(), rental.getEndDate(), rental.getRentCents(),
                        rental.getDepositCents(), rental.getPlatformFeeCents(), rental.getCommissionCents()));
        rental.setContractId(contract.id());
        eventPublisher.publishEvent(new RentalPaidEvent(
                rental.getId(), event.paymentId(), rental.getLenderId(),
                rental.getRentCents(), rental.getPlatformFeeCents(), rental.getCommissionCents()));
    }

    @Transactional
    public void handleDepositAuthorized(DepositAuthorizedEvent event) {
        RentalEntity rental = rentalRepository.findById(event.rentalId()).orElse(null);
        if (rental == null) {
            log.warn("Deposit {} authorized for unknown rental {}", event.paymentId(), event.rentalId());
            return;
        }
        if (rental.getStatus() == RentalStatus.CANCELLED) {
            paymentFacade.releaseDeposit(event.paymentId());
            rental.setDepositStatus(DepositStatus.RELEASED);
            return;
        }
        if (rental.getDepositStatus() == DepositStatus.PENDING
                || rental.getDepositStatus() == DepositStatus.FAILED
                || rental.getDepositStatus() == DepositStatus.CANCELLED) {
            rental.setDepositPaymentId(event.paymentId());
            rental.setDepositStatus(DepositStatus.AUTHORIZED);
        }
    }

    @Transactional
    public void handleRentPaymentFailed(PaymentFailedEvent event) {
        RentalEntity rental = rentalRepository.findById(event.referenceId()).orElse(null);
        if (rental == null || rental.getStatus() != RentalStatus.PENDING_PAYMENT) {
            return;
        }
        transition(rental, RentalStatus.CANCELLED);
        releaseDeposit(rental);
        eventPublisher.publishEvent(new RentalCancelledEvent(rental.getId()));
    }

    @Transactional
    public void handleDepositFailed(PaymentFailedEvent event) {
        RentalEntity rental = rentalRepository.findById(event.referenceId()).orElse(null);
        if (rental == null) {
            return;
        }
        if (rental.getDepositStatus() == DepositStatus.PENDING
                || rental.getDepositStatus() == DepositStatus.FAILED) {
            rental.setDepositStatus(event.reason() == PaymentFailureReason.CANCELLED
                    ? DepositStatus.CANCELLED : DepositStatus.FAILED);
        }
    }

    @Transactional
    public int expireOverdueRentals() {
        Instant cutoff = Instant.now(clock).minus(paymentExpiry);
        List<RentalEntity> overdue =
                rentalRepository.findByStatusAndCreatedAtBefore(RentalStatus.PENDING_PAYMENT, cutoff);
        for (RentalEntity rental : overdue) {
            transition(rental, RentalStatus.CANCELLED);
            releaseDeposit(rental);
            eventPublisher.publishEvent(new RentalCancelledEvent(rental.getId()));
        }
        if (!overdue.isEmpty()) {
            log.info("Expired {} unpaid rental(s)", overdue.size());
        }
        return overdue.size();
    }

    // ------------------------------------------------------------ RentalAdminService

    @Override
    @Transactional(readOnly = true)
    public List<RentalDisputeInfo> listDisputes() {
        return disputeRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(this::toDisputeInfo)
                .toList();
    }

    @Override
    @Transactional
    public RentalDisputeInfo resolveDispute(UUID disputeId, long captureCents, UUID adminId) {
        RentalDisputeEntity dispute = disputeRepository.findById(disputeId)
                .orElseThrow(() -> ApiException.notFound("Dispute not found"));
        if (!"OPEN".equals(dispute.getStatus())) {
            throw ApiException.conflict("This dispute is already resolved");
        }
        RentalEntity rental = requireRental(dispute.getRentalId());
        if (rental.getStatus() != RentalStatus.DISPUTED) {
            throw ApiException.conflict("The rental is not in dispute");
        }
        if (captureCents < 0 || captureCents > rental.getDepositCents()) {
            throw ApiException.badRequest("The capture amount must be between 0 and the deposit");
        }
        String resolution;
        if (captureCents > 0) {
            if (rental.getDepositStatus() != DepositStatus.AUTHORIZED
                    || rental.getDepositPaymentId() == null) {
                throw ApiException.conflict("No authorized deposit is available to capture");
            }
            paymentFacade.captureDeposit(rental.getDepositPaymentId(), rental.getLenderId(), captureCents);
            rental.setDepositStatus(DepositStatus.CAPTURED);
            resolution = "CAPTURE";
        } else {
            releaseDeposit(rental);
            resolution = "RELEASE";
        }
        transition(rental, RentalStatus.COMPLETED);
        dispute.resolve(resolution, captureCents, adminId, Instant.now(clock));
        eventPublisher.publishEvent(new RentalCompletedEvent(
                rental.getId(), rental.getRenterId(), rental.getLenderId(), rental.getItemId()));
        return toDisputeInfo(dispute);
    }

    private void releaseDeposit(RentalEntity rental) {
        if (rental.getDepositPaymentId() == null) {
            if (rental.getDepositStatus() == DepositStatus.PENDING) {
                rental.setDepositStatus(DepositStatus.RELEASED);
            }
            return;
        }
        if (rental.getDepositStatus() == DepositStatus.AUTHORIZED) {
            paymentFacade.releaseDeposit(rental.getDepositPaymentId());
            rental.setDepositStatus(DepositStatus.RELEASED);
        } else if (rental.getDepositStatus() == DepositStatus.PENDING) {
            paymentFacade.releaseDeposit(rental.getDepositPaymentId());
            rental.setDepositStatus(DepositStatus.CANCELLED);
        }
    }

    private void transition(RentalEntity rental, RentalStatus target) {
        if (!stateMachine.canTransition(rental.getStatus(), target)) {
            throw ApiException.conflict("This action is not allowed while the rental is " + rental.getStatus());
        }
        rental.setStatus(target);
    }

    private RentalEntity requireRental(UUID rentalId) {
        return rentalRepository.findById(rentalId)
                .orElseThrow(() -> ApiException.notFound("Rental not found"));
    }

    private RentalEntity requireLender(UUID lenderId, UUID rentalId) {
        RentalEntity rental = requireRental(rentalId);
        if (!rental.getLenderId().equals(lenderId)) {
            throw ApiException.forbidden("This rental belongs to another lender");
        }
        return rental;
    }

    private RentalView toView(RentalEntity r) {
        String title;
        try {
            title = catalogFacade.getRentalItem(r.getItemId()).title();
        } catch (ApiException ex) {
            title = "(item unavailable)";
        }
        return new RentalView(r.getId(), r.getItemId(), title, r.getRenterId(), r.getLenderId(),
                r.getStatus().name(), r.getStartDate(), r.getEndDate(), r.getRentCents(),
                r.getDepositCents(), r.getPlatformFeeCents(), r.getCommissionCents(),
                r.getDepositStatus().name(), r.getContractId(), r.getRentPaymentId(),
                r.getDepositPaymentId(), r.getCreatedAt());
    }

    private RentalDisputeInfo toDisputeInfo(RentalDisputeEntity d) {
        return new RentalDisputeInfo(d.getId(), d.getRentalId(), d.getOpenedBy(), d.getReason(),
                d.getStatus(), d.getResolution(), d.getCaptureCents(), d.getResolvedBy(),
                d.getResolvedAt(), d.getCreatedAt());
    }

    private long percent(long amountCents, BigDecimal rate) {
        return BigDecimal.valueOf(amountCents)
                .multiply(rate)
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact();
    }
}
