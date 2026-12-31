package tn.markethub;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import tn.markethub.shared.PaymentKind;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class OrderPaymentIntegrationTest extends AbstractIntegrationTest {

    @Test
    void fullOrderPaymentFlowWritesLedgerAndIgnoresDuplicateWebhook() throws Exception {
        String sellerToken = sellerToken(uniqueEmail("seller"));
        JsonNode shop = createShop(sellerToken, "Order Shop");
        JsonNode product = createProduct(sellerToken, shop.path("id").asText(),
                categoryIdBySlug("electronique"), "Wireless Headphones", 10000, 5);
        String productId = product.path("id").asText();

        String buyerEmail = uniqueEmail("buyer");
        register(buyerEmail, "Buyer", roles("BUYER"));
        String buyerToken = login(buyerEmail);
        postJson("/api/cart", buyerToken, Map.of("productId", productId, "quantity", 2));

        MvcResult orderResult = mockMvc.perform(post("/api/orders")
                        .header("Authorization", "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"termsAccepted\":true}"))
                .andExpect(status().isCreated()).andReturn();
        JsonNode created = objectMapper.readTree(orderResult.getResponse().getContentAsString());
        UUID orderId = UUID.fromString(created.path("orderId").asText());
        assertEquals(20000, created.path("totalCents").asLong());
        assertEquals(2000, created.path("commissionCents").asLong());
        assertTrue(created.path("checkoutUrl").asText().contains("stripe.test"));
        assertEquals(3, jdbcTemplate.queryForObject(
                "SELECT stock FROM product WHERE id = ?", Integer.class, UUID.fromString(productId)));
        assertEquals(1, jdbcTemplate.queryForObject(
                "SELECT count(*) FROM stock_reservation WHERE order_id = ?", Integer.class, orderId));

        UUID paymentId = paymentIdForReference(orderId, PaymentKind.ORDER);
        String eventId = "evt_dup_" + UUID.randomUUID();
        String payload = webhookEvent(eventId, "checkout.session.completed",
                completedSession(PaymentKind.ORDER, orderId, paymentId.toString()));
        assertEquals(200, postSignedWebhook(payload));

        MvcResult order = getJson("/api/orders/" + orderId, buyerToken);
        assertEquals(200, order.getResponse().getStatus());
        assertTrue(order.getResponse().getContentAsString().contains("\"status\":\"PAID\""));
        assertEquals("SUCCEEDED", jdbcTemplate.queryForObject(
                "SELECT status FROM payment WHERE id = ?", String.class, paymentId));

        Map<String, Long> ledger = ledgerFor(paymentId);
        assertEquals(18000L, ledger.get("SELLER:" + sellerIdOf(sellerToken)));
        assertEquals(2000L, ledger.get("PLATFORM"));
        assertEquals(1, jdbcTemplate.queryForObject(
                "SELECT count(*) FROM processed_stripe_event WHERE event_id = ?", Integer.class, eventId));

        // Same webhook event sent twice: acknowledged but not processed a second time.
        assertEquals(200, postSignedWebhook(payload));
        assertEquals(2, jdbcTemplate.queryForObject(
                "SELECT count(*) FROM ledger_entry WHERE payment_id = ?", Integer.class, paymentId));
        assertEquals(1, jdbcTemplate.queryForObject(
                "SELECT count(*) FROM processed_stripe_event WHERE event_id = ?", Integer.class, eventId));
    }

    @Test
    void invalidWebhookSignatureIsRejectedAndOrderStaysPending() throws Exception {
        String sellerToken = sellerToken(uniqueEmail("seller"));
        JsonNode shop = createShop(sellerToken, "Signature Shop");
        JsonNode product = createProduct(sellerToken, shop.path("id").asText(),
                categoryIdBySlug("maison"), "Signature Lamp", 3000, 4);
        String buyerEmail = uniqueEmail("buyer");
        register(buyerEmail, "Buyer", roles("BUYER"));
        String buyerToken = login(buyerEmail);
        postJson("/api/cart", buyerToken, Map.of("productId", product.path("id").asText(), "quantity", 1));
        JsonNode created = postJson("/api/orders", buyerToken, Map.of("termsAccepted", true));
        UUID orderId = UUID.fromString(created.path("orderId").asText());
        UUID paymentId = paymentIdForReference(orderId, PaymentKind.ORDER);

        String eventId = "evt_bad_signature_" + UUID.randomUUID();
        String payload = webhookEvent(eventId, "checkout.session.completed",
                completedSession(PaymentKind.ORDER, orderId, paymentId.toString()));
        assertEquals(400, postWebhook(payload, "t=1,v1=deadbeef"));
        assertTrue(getJson("/api/orders/" + orderId, buyerToken)
                .getResponse().getContentAsString().contains("PENDING_PAYMENT"));
        assertEquals("PENDING", jdbcTemplate.queryForObject(
                "SELECT status FROM payment WHERE id = ?", String.class, paymentId));
        assertEquals(0, jdbcTemplate.queryForObject(
                "SELECT count(*) FROM processed_stripe_event WHERE event_id = ?", Integer.class, eventId));
    }

    @Test
    void paymentFailureRestoresStockAndMarksOrderFailed() throws Exception {
        String sellerToken = sellerToken(uniqueEmail("seller"));
        JsonNode shop = createShop(sellerToken, "Failure Shop");
        JsonNode product = createProduct(sellerToken, shop.path("id").asText(),
                categoryIdBySlug("sport"), "Failure Ball", 2500, 2);
        String productId = product.path("id").asText();
        String buyerEmail = uniqueEmail("buyer");
        register(buyerEmail, "Buyer", roles("BUYER"));
        String buyerToken = login(buyerEmail);
        postJson("/api/cart", buyerToken, Map.of("productId", productId, "quantity", 1));
        JsonNode created = postJson("/api/orders", buyerToken, Map.of("termsAccepted", true));
        UUID orderId = UUID.fromString(created.path("orderId").asText());
        assertEquals(1, stockOf(productId));
        UUID paymentId = paymentIdForReference(orderId, PaymentKind.ORDER);

        String payload = webhookEvent("payment_intent.payment_failed",
                paymentObject(PaymentKind.ORDER, orderId, paymentId.toString()));
        assertEquals(200, postSignedWebhook(payload));
        assertTrue(getJson("/api/orders/" + orderId, buyerToken)
                .getResponse().getContentAsString().contains("PAYMENT_FAILED"));
        assertEquals(2, stockOf(productId));
        assertEquals("FAILED", jdbcTemplate.queryForObject(
                "SELECT status FROM payment WHERE id = ?", String.class, paymentId));
        assertEquals(0, jdbcTemplate.queryForObject(
                "SELECT count(*) FROM ledger_entry WHERE payment_id = ?", Integer.class, paymentId));
    }

    @Test
    void expiredCheckoutCancelsOrderAndRestoresStock() throws Exception {
        String sellerToken = sellerToken(uniqueEmail("seller"));
        JsonNode shop = createShop(sellerToken, "Expiry Shop");
        JsonNode product = createProduct(sellerToken, shop.path("id").asText(),
                categoryIdBySlug("livres"), "Expiry Book", 1500, 2);
        String productId = product.path("id").asText();
        String buyerEmail = uniqueEmail("buyer");
        register(buyerEmail, "Buyer", roles("BUYER"));
        String buyerToken = login(buyerEmail);
        postJson("/api/cart", buyerToken, Map.of("productId", productId, "quantity", 1));
        JsonNode created = postJson("/api/orders", buyerToken, Map.of("termsAccepted", true));
        UUID orderId = UUID.fromString(created.path("orderId").asText());
        UUID paymentId = paymentIdForReference(orderId, PaymentKind.ORDER);
        assertEquals(1, stockOf(productId));

        String payload = webhookEvent("checkout.session.expired",
                completedSession(PaymentKind.ORDER, orderId, paymentId.toString()));
        assertEquals(200, postSignedWebhook(payload));
        assertTrue(getJson("/api/orders/" + orderId, buyerToken)
                .getResponse().getContentAsString().contains("CANCELLED"));
        assertEquals(2, stockOf(productId));
        assertEquals("CANCELLED", jdbcTemplate.queryForObject(
                "SELECT status FROM payment WHERE id = ?", String.class, paymentId));
    }

    @Test
    void twoConcurrentPurchasesOfTheLastItemOnlyOneSucceeds() throws Exception {
        String sellerToken = sellerToken(uniqueEmail("seller"));
        JsonNode shop = createShop(sellerToken, "Concurrency Shop");
        JsonNode product = createProduct(sellerToken, shop.path("id").asText(),
                categoryIdBySlug("electronique"), "Last Item", 4000, 1);
        String productId = product.path("id").asText();

        String buyerAEmail = uniqueEmail("buyer");
        String buyerBEmail = uniqueEmail("buyer");
        register(buyerAEmail, "Buyer A", roles("BUYER"));
        register(buyerBEmail, "Buyer B", roles("BUYER"));
        String buyerAToken = login(buyerAEmail);
        String buyerBToken = login(buyerBEmail);
        postJson("/api/cart", buyerAToken, Map.of("productId", productId, "quantity", 1));
        postJson("/api/cart", buyerBToken, Map.of("productId", productId, "quantity", 1));

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch go = new CountDownLatch(1);
        try {
            List<Future<Integer>> futures = List.of(
                    executor.submit(() -> concurrentOrder(buyerAToken, ready, go)),
                    executor.submit(() -> concurrentOrder(buyerBToken, ready, go)));
            ready.await();
            go.countDown();
            int first = futures.get(0).get();
            int second = futures.get(1).get();
            List<Integer> statuses = List.of(first, second);
            assertTrue(statuses.contains(201), "one order should succeed: " + statuses);
            assertTrue(statuses.contains(409), "the other must conflict: " + statuses);
        } finally {
            executor.shutdownNow();
        }
        assertEquals(0, stockOf(productId));
        assertEquals(1, jdbcTemplate.queryForObject(
                "SELECT count(*) FROM customer_order o JOIN order_line l ON l.order_id = o.id WHERE l.product_id = ?",
                Integer.class, UUID.fromString(productId)));
    }

    private int concurrentOrder(String token, CountDownLatch ready, CountDownLatch go) throws Exception {
        ready.countDown();
        go.await();
        MvcResult result = mockMvc.perform(post("/api/orders")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"termsAccepted\":true}"))
                .andReturn();
        return result.getResponse().getStatus();
    }

    private Map<String, Long> ledgerFor(UUID paymentId) {
        Map<String, Long> ledger = new java.util.HashMap<>();
        jdbcTemplate.query("SELECT account, amount_cents FROM ledger_entry WHERE payment_id = ?",
                rs -> {
                    ledger.merge(rs.getString("account"), rs.getLong("amount_cents"), Long::sum);
                }, paymentId);
        return ledger;
    }

    private int stockOf(String productId) {
        return jdbcTemplate.queryForObject(
                "SELECT stock FROM product WHERE id = ?", Integer.class, UUID.fromString(productId));
    }

    private String sellerIdOf(String token) throws Exception {
        MvcResult me = getJson("/api/me", token);
        return objectMapper.readTree(me.getResponse().getContentAsString()).path("id").asText();
    }
}
