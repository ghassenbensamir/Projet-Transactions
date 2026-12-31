package tn.markethub.payment.internal.service;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import tn.markethub.payment.internal.domain.LedgerEntryEntity;
import tn.markethub.payment.internal.domain.LedgerEntryRepository;
import tn.markethub.shared.OrderPaidEvent;
import tn.markethub.shared.RentalPaidEvent;
import tn.markethub.shared.SellerShare;

import java.util.UUID;

/**
 * Writes the internal double-entry style ledger: platform commission and seller/lender shares.
 */
@Component
public class PaymentLedgerListener {

    private final LedgerEntryRepository ledgerEntryRepository;

    public PaymentLedgerListener(LedgerEntryRepository ledgerEntryRepository) {
        this.ledgerEntryRepository = ledgerEntryRepository;
    }

    @EventListener
    public void onOrderPaid(OrderPaidEvent event) {
        for (SellerShare share : event.sellerShares()) {
            if (share.amountCents() != 0) {
                ledgerEntryRepository.save(new LedgerEntryEntity(
                        UUID.randomUUID(), event.paymentId(),
                        "SELLER:" + share.sellerId(), share.amountCents(), "ORDER_PAYMENT"));
            }
        }
        if (event.commissionCents() != 0) {
            ledgerEntryRepository.save(new LedgerEntryEntity(
                    UUID.randomUUID(), event.paymentId(),
                    "PLATFORM", event.commissionCents(), "ORDER_PAYMENT"));
        }
    }

    @EventListener
    public void onRentalPaid(RentalPaidEvent event) {
        long lenderAmount = event.rentCents() - event.commissionCents();
        if (lenderAmount != 0) {
            ledgerEntryRepository.save(new LedgerEntryEntity(
                    UUID.randomUUID(), event.paymentId(),
                    "LENDER:" + event.lenderId(), lenderAmount, "RENTAL_RENT"));
        }
        long platformAmount = event.platformFeeCents() + event.commissionCents();
        if (platformAmount != 0) {
            ledgerEntryRepository.save(new LedgerEntryEntity(
                    UUID.randomUUID(), event.paymentId(),
                    "PLATFORM", platformAmount, "RENTAL_RENT"));
        }
    }
}

