package tn.markethub.payment.internal.infra;

import com.stripe.Stripe;
import com.stripe.exception.StripeException;
import com.stripe.model.PaymentIntent;
import com.stripe.model.Refund;
import com.stripe.model.checkout.Session;
import com.stripe.net.RequestOptions;
import com.stripe.param.PaymentIntentCaptureParams;
import com.stripe.param.RefundCreateParams;
import com.stripe.param.checkout.SessionCreateParams;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import tn.markethub.payment.StripeGateway;
import tn.markethub.shared.ApiException;

@Service
public class StripeSdkGateway implements StripeGateway {

    private final String secretKey;

    public StripeSdkGateway(@Value("${app.payments.stripe-secret-key:}") String secretKey) {
        this.secretKey = secretKey;
    }

    private void requireConfigured() {
        if (secretKey == null || secretKey.isBlank()) {
            throw ApiException.serviceUnavailable("Stripe is not configured (STRIPE_SECRET_KEY missing)");
        }
        Stripe.apiKey = secretKey;
    }

    @Override
    public CreatedSession createCheckout(CheckoutParams params) {
        requireConfigured();
        try {
            SessionCreateParams.LineItem.PriceData.ProductData productData =
                    SessionCreateParams.LineItem.PriceData.ProductData.builder()
                            .setName(params.description())
                            .build();
            SessionCreateParams.LineItem.PriceData priceData =
                    SessionCreateParams.LineItem.PriceData.builder()
                            .setCurrency("eur")
                            .setUnitAmount(params.amountCents())
                            .setProductData(productData)
                            .build();
            SessionCreateParams.Builder builder = SessionCreateParams.builder()
                    .setMode(SessionCreateParams.Mode.PAYMENT)
                    .setSuccessUrl(params.successUrl())
                    .setCancelUrl(params.cancelUrl())
                    .setClientReferenceId(params.referenceId().toString())
                    .addLineItem(SessionCreateParams.LineItem.builder()
                            .setQuantity(1L)
                            .setPriceData(priceData)
                            .build());
            params.metadata().forEach(builder::putMetadata);
            SessionCreateParams.PaymentIntentData.Builder intentData =
                    SessionCreateParams.PaymentIntentData.builder();
            params.metadata().forEach(intentData::putMetadata);
            if (params.manualCapture()) {
                intentData.setCaptureMethod(SessionCreateParams.PaymentIntentData.CaptureMethod.MANUAL);
            }
            builder.setPaymentIntentData(intentData.build());
            RequestOptions options = RequestOptions.builder()
                    .setIdempotencyKey(params.idempotencyKey())
                    .build();
            Session session = Session.create(builder.build(), options);
            return new CreatedSession(session.getId(), session.getUrl(), session.getPaymentIntent());
        } catch (StripeException ex) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Stripe error: " + ex.getMessage(), ex);
        }
    }

    @Override
    public void refund(String paymentIntentId, long amountCents) {
        requireConfigured();
        try {
            RefundCreateParams params = RefundCreateParams.builder()
                    .setPaymentIntent(paymentIntentId)
                    .setAmount(amountCents)
                    .build();
            RequestOptions options = RequestOptions.builder()
                    .setIdempotencyKey("refund-" + paymentIntentId + "-" + amountCents)
                    .build();
            Refund.create(params, options);
        } catch (StripeException ex) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Stripe refund error: " + ex.getMessage(), ex);
        }
    }

    @Override
    public void cancelPaymentIntent(String paymentIntentId) {
        requireConfigured();
        try {
            PaymentIntent.retrieve(paymentIntentId).cancel();
        } catch (StripeException ex) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Stripe cancel error: " + ex.getMessage(), ex);
        }
    }

    @Override
    public void capturePaymentIntent(String paymentIntentId, long amountCents) {
        requireConfigured();
        try {
            PaymentIntentCaptureParams params = PaymentIntentCaptureParams.builder()
                    .setAmountToCapture(amountCents)
                    .build();
            PaymentIntent.retrieve(paymentIntentId).capture(params);
        } catch (StripeException ex) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Stripe capture error: " + ex.getMessage(), ex);
        }
    }
}
