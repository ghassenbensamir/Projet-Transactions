package tn.markethub.payment.internal.web;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.markethub.payment.internal.service.PaymentModels.PaymentView;
import tn.markethub.payment.internal.service.PaymentService;

import java.util.UUID;

@RestController
@RequestMapping("/api/admin/payments")
@PreAuthorize("hasRole('ADMIN')")
public class AdminPaymentController {

    private final PaymentService paymentService;

    public AdminPaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping("/{id}/refund")
    public PaymentView refund(@PathVariable UUID id,
                              @RequestBody(required = false) RefundRequest request) {
        paymentService.refund(id, request == null ? null : request.amountCents());
        return paymentService.view(id);
    }

    public record RefundRequest(Long amountCents) {
    }
}
