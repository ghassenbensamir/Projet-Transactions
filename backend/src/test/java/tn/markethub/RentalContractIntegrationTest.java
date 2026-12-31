package tn.markethub;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import tn.markethub.shared.PaymentKind;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class RentalContractIntegrationTest extends AbstractIntegrationTest {

    @Test
    void completeRentalFlowProducesSignedContractAndReview() throws Exception {
        String lenderEmail = uniqueEmail("lender");
        String lenderToken = lenderToken(lenderEmail);
        UUID lenderId = UUID.fromString(userId(lenderToken));
        JsonNode item = createRentalItem(lenderToken, "Appareil photo", 2000, 10000);
        String itemId = item.path("id").asText();

        String renterEmail = uniqueEmail("renter");
        register(renterEmail, "Renter", roles("BUYER"));
        String renterToken = login(renterEmail);
        LocalDate start = LocalDate.now().plusDays(1);
        LocalDate end = start.plusDays(1);

        JsonNode created = postJson("/api/rentals", renterToken,
                Map.of("itemId", itemId, "startDate", start.toString(), "endDate", end.toString()));
        UUID rentalId = UUID.fromString(created.path("rentalId").asText());
        assertEquals(4000, created.path("rentCents").asLong());
        assertEquals(200, created.path("platformFeeCents").asLong());
        assertEquals(400, created.path("commissionCents").asLong());
        assertEquals(10000, created.path("depositCents").asLong());
        assertEquals("http://stripe.test/checkout/RENT_" + rentalId,
                created.path("rentCheckoutUrl").asText());
        assertEquals("http://stripe.test/checkout/DEPOSIT_" + rentalId,
                created.path("depositCheckoutUrl").asText());

        // Overlapping reservation on the same period is refused by the database exclusion constraint.
        String otherEmail = uniqueEmail("renter");
        register(otherEmail, "Other Renter", roles("BUYER"));
        String otherToken = login(otherEmail);
        assertEquals(409, postRaw("/api/rentals", otherToken,
                Map.of("itemId", itemId, "startDate", start.toString(), "endDate", end.toString())));

        // Adjacent period (end + 1) is accepted.
        JsonNode adjacent = postJson("/api/rentals", otherToken,
                Map.of("itemId", itemId, "startDate", end.plusDays(1).toString(),
                        "endDate", end.plusDays(2).toString()));
        assertNotNull(adjacent.path("rentalId").asText());

        // Availability exposes the blocked range.
        MvcResult availability = getJson("/api/rental-items/" + itemId + "/availability?from="
                + start + "&to=" + end.plusDays(5), null);
        assertEquals(200, availability.getResponse().getStatus());
        assertEquals(2, objectMapper.readTree(availability.getResponse().getContentAsString()).size());

        // Rent paid -> CONFIRMED + signed contract + ledger.
        UUID rentPaymentId = paymentIdForReference(rentalId, PaymentKind.RENT);
        assertEquals(200, postSignedWebhook(webhookEvent("checkout.session.completed",
                completedSession(PaymentKind.RENT, rentalId, rentPaymentId.toString()))));

        JsonNode rental = getRental(renterToken, rentalId);
        assertEquals("CONFIRMED", rental.path("status").asText());
        String contractId = rental.path("contractId").asText();
        assertFalse(contractId.isBlank());

        Map<String, Long> ledger = ledgerFor(rentPaymentId);
        assertEquals(3600L, ledger.get("LENDER:" + lenderId));
        assertEquals(600L, ledger.get("PLATFORM"));

        // Deposit pre-authorization -> AUTHORIZED.
        UUID depositPaymentId = paymentIdForReference(rentalId, PaymentKind.DEPOSIT);
        assertEquals(200, postSignedWebhook(webhookEvent("payment_intent.amount_capturable_updated",
                paymentObject(PaymentKind.DEPOSIT, rentalId, depositPaymentId.toString()))));
        assertEquals("AUTHORIZED", getRental(renterToken, rentalId).path("depositStatus").asText());

        // Contract is verifiable, downloadable and can be accepted by both parties.
        JsonNode verification = getJsonNode("/api/contracts/" + contractId + "/verify", renterToken);
        assertTrue(verification.path("valid").asBoolean());
        assertEquals(4, verification.path("checks").size());
        for (JsonNode check : verification.path("checks")) {
            assertTrue(check.path("valid").asBoolean(), check.toString());
        }
        mockMvc.perform(get("/api/contracts/" + contractId + "/pdf")
                        .header("Authorization", "Bearer " + renterToken))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .content().contentType(MediaType.APPLICATION_PDF));
        assertEquals(200, postRaw("/api/contracts/" + contractId + "/accept", renterToken, null));
        assertEquals(200, postRaw("/api/contracts/" + contractId + "/accept", lenderToken, null));
        assertEquals(200, postRaw("/api/contracts/" + contractId + "/accept", renterToken, null));
        JsonNode contract = getJsonNode("/api/contracts/" + contractId, renterToken);
        assertEquals(2, contract.path("acceptances").size());

        // Handover then damage-free return -> COMPLETED, deposit released.
        MvcResult handover = patchJson("/api/lender/rentals/" + rentalId + "/handover", lenderToken, null);
        assertEquals(200, handover.getResponse().getStatus());
        assertEquals("ACTIVE", objectMapper.readTree(handover.getResponse().getContentAsString())
                .path("status").asText());
        MvcResult returned = patchJson("/api/lender/rentals/" + rentalId + "/return", lenderToken,
                Map.of("damaged", false));
        assertEquals(200, returned.getResponse().getStatus());
        JsonNode returnedRental = objectMapper.readTree(returned.getResponse().getContentAsString());
        assertEquals("COMPLETED", returnedRental.path("status").asText());
        assertEquals("RELEASED", returnedRental.path("depositStatus").asText());
        verify(stripeGateway).cancelPaymentIntent("pi_DEPOSIT_" + rentalId);

        // Review allowed after completion, refused twice, refused without a completed transaction.
        assertEquals(201, postRaw("/api/reviews", renterToken,
                Map.of("kind", "RENTAL", "referenceId", rentalId.toString(), "rating", 5,
                        "comment", "Excellent item")));
        assertEquals(409, postRaw("/api/reviews", renterToken,
                Map.of("kind", "RENTAL", "referenceId", rentalId.toString(), "rating", 4)));
        assertEquals(409, postRaw("/api/reviews", otherToken,
                Map.of("kind", "RENTAL", "referenceId", UUID.randomUUID().toString(), "rating", 5)));

        JsonNode summary = getJsonNode("/api/users/" + lenderId + "/reviews", null);
        assertEquals(1, summary.path("count").asLong());
        assertEquals(5.0, summary.path("average").asDouble());
        assertEquals(3.75, summary.path("bayesianAverage").asDouble(), 0.0001);
        JsonNode itemSummary = getJsonNode("/api/rental-items/" + itemId + "/reviews", null);
        assertEquals(1, itemSummary.path("count").asLong());
    }

    @Test
    void damagedReturnCreatesDisputeAndAdminCaptureIsReflected() throws Exception {
        String lenderToken = lenderToken(uniqueEmail("lender"));
        JsonNode item = createRentalItem(lenderToken, "Drone", 3000, 20000);
        String itemId = item.path("id").asText();
        String renterEmail = uniqueEmail("renter");
        register(renterEmail, "Renter", roles("BUYER"));
        String renterToken = login(renterEmail);
        LocalDate start = LocalDate.now().plusDays(2);
        JsonNode created = postJson("/api/rentals", renterToken,
                Map.of("itemId", itemId, "startDate", start.toString(), "endDate", start.toString()));
        UUID rentalId = UUID.fromString(created.path("rentalId").asText());

        UUID rentPaymentId = paymentIdForReference(rentalId, PaymentKind.RENT);
        assertEquals(200, postSignedWebhook(webhookEvent("checkout.session.completed",
                completedSession(PaymentKind.RENT, rentalId, rentPaymentId.toString()))));
        UUID depositPaymentId = paymentIdForReference(rentalId, PaymentKind.DEPOSIT);
        assertEquals(200, postSignedWebhook(webhookEvent("checkout.session.completed",
                completedSession(PaymentKind.DEPOSIT, rentalId, depositPaymentId.toString()))));
        assertEquals(200, patchJson("/api/lender/rentals/" + rentalId + "/handover", lenderToken, null)
                .getResponse().getStatus());

        MvcResult returnResult = patchJson("/api/lender/rentals/" + rentalId + "/return", lenderToken,
                Map.of("damaged", true, "damageDescription", "Cracked lens"));
        assertEquals(200, returnResult.getResponse().getStatus());
        assertEquals("DISPUTED", objectMapper.readTree(returnResult.getResponse().getContentAsString())
                .path("status").asText());

        String adminToken = adminToken();
        JsonNode disputes = getJsonNode("/api/admin/disputes", adminToken);
        String disputeId = null;
        for (JsonNode dispute : disputes) {
            if (dispute.path("rentalId").asText().equals(rentalId.toString())
                    && dispute.path("status").asText().equals("OPEN")) {
                disputeId = dispute.path("id").asText();
            }
        }
        assertNotNull(disputeId, "the open dispute should be listed for the admin");

        JsonNode resolved = postJson("/api/admin/disputes/" + disputeId + "/resolve", adminToken,
                Map.of("resolution", "CAPTURE", "captureCents", 5000));
        assertEquals("RESOLVED", resolved.path("status").asText());
        assertEquals(5000, resolved.path("captureCents").asLong());
        verify(stripeGateway).capturePaymentIntent("pi_DEPOSIT_" + rentalId, 5000);

        JsonNode rental = getRental(renterToken, rentalId);
        assertEquals("COMPLETED", rental.path("status").asText());
        assertEquals("CAPTURED", rental.path("depositStatus").asText());
        Map<String, Long> ledger = ledgerFor(depositPaymentId);
        assertTrue(ledger.values().stream().anyMatch(v -> v == 5000L));
    }

    private JsonNode createRentalItem(String lenderToken, String title, long daily, long deposit) throws Exception {
        return postJson("/api/lender/items", lenderToken, Map.of(
                "categoryId", categoryIdBySlug("electronique"),
                "title", title,
                "description", "Rental item " + title,
                "dailyPriceCents", daily,
                "depositCents", deposit));
    }

    private String userId(String token) throws Exception {
        MvcResult me = getJson("/api/me", token);
        return objectMapper.readTree(me.getResponse().getContentAsString()).path("id").asText();
    }

    private JsonNode getRental(String token, UUID rentalId) throws Exception {
        return getJsonNode("/api/rentals/" + rentalId, token);
    }

    private JsonNode getJsonNode(String url, String token) throws Exception {
        MvcResult result = getJson(url, token);
        assertEquals(200, result.getResponse().getStatus(),
                result.getResponse().getContentAsString());
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private Map<String, Long> ledgerFor(UUID paymentId) {
        Map<String, Long> ledger = new HashMap<>();
        jdbcTemplate.query("SELECT account, amount_cents FROM ledger_entry WHERE payment_id = ?",
                rs -> {
                    ledger.merge(rs.getString("account"), rs.getLong("amount_cents"), Long::sum);
                }, paymentId);
        return ledger;
    }
}
