package tn.markethub;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import tn.markethub.payment.StripeGateway;
import tn.markethub.shared.PaymentKind;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Shared PostgreSQL Testcontainer and helpers for HTTP-level integration tests.
 * Stripe outbound calls are replaced by a Mockito bean; inbound webhooks are signed with the
 * real test webhook secret so signature verification is exercised for real.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class AbstractIntegrationTest {

    public static final String PASSWORD = "Password123!";

    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("markethub")
            .withUsername("markethub")
            .withPassword("markethub");

    static {
        POSTGRES.start();
    }

    @DynamicPropertySource
    static void datasourceProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected ObjectMapper objectMapper;

    @Autowired
    protected JdbcTemplate jdbcTemplate;

    @Value("${app.payments.stripe-webhook-secret}")
    protected String webhookSecret;

    @MockitoBean
    protected StripeGateway stripeGateway;

    private static final AtomicInteger EVENT_SEQUENCE = new AtomicInteger();

    @BeforeEach
    void stubStripeGateway() {
        when(stripeGateway.createCheckout(any())).thenAnswer(invocation -> {
            StripeGateway.CheckoutParams params = invocation.getArgument(0);
            String prefix = params.kind().name() + "_" + params.referenceId();
            return new StripeGateway.CreatedSession(
                    "cs_" + prefix, "http://stripe.test/checkout/" + prefix, "pi_" + prefix);
        });
    }

    protected String uniqueEmail(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8) + "@test.local";
    }

    protected JsonNode register(String email, String fullName, List<String> roles) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "email", email, "fullName", fullName, "password", PASSWORD, "roles", roles));
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    protected String login(String email) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("email", email, "password", PASSWORD));
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .path("accessToken").asText();
    }

    protected String adminToken() throws Exception {
        String body = objectMapper.writeValueAsString(
                Map.of("email", "admin@test.local", "password", "Admin1234!"));
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .path("accessToken").asText();
    }

    protected String approveUser(String adminToken, String userId) throws Exception {
        mockMvc.perform(post("/api/admin/users/" + userId + "/approve")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
        return userId;
    }

    protected JsonNode createShop(String sellerToken, String name) throws Exception {
        return postJson("/api/seller/shops", sellerToken, Map.of("name", name, "description", "shop"));
    }

    protected JsonNode createProduct(String sellerToken, String shopId, String categoryId,
                                     String title, long priceCents, int stock) throws Exception {
        return postJson("/api/seller/products", sellerToken, Map.of(
                "shopId", shopId,
                "categoryId", categoryId,
                "title", title,
                "description", "description of " + title,
                "priceCents", priceCents,
                "stock", stock));
    }

    protected String categoryIdBySlug(String slug) throws Exception {
        MvcResult result = mockMvc.perform(get("/api/categories"))
                .andExpect(status().isOk()).andReturn();
        for (JsonNode category : objectMapper.readTree(result.getResponse().getContentAsString())) {
            if (category.path("slug").asText().equals(slug)) {
                return category.path("id").asText();
            }
        }
        throw new IllegalStateException("Category not found: " + slug);
    }

    protected JsonNode postJson(String url, String token, Object body) throws Exception {
        String payload = objectMapper.writeValueAsString(body);
        MvcResult result = mockMvc.perform(post(url)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andReturn();
        String content = result.getResponse().getContentAsString();
        if (result.getResponse().getStatus() >= 400) {
            throw new IllegalStateException("POST " + url + " failed with "
                    + result.getResponse().getStatus() + ": " + content);
        }
        return content.isBlank() ? objectMapper.createObjectNode() : objectMapper.readTree(content);
    }

    /**
     * Signs a Stripe webhook payload exactly like Stripe does (HMAC-SHA256 over "t.payload").
     */
    protected String signStripePayload(String payload) throws Exception {
        String timestamp = String.valueOf(System.currentTimeMillis() / 1000);
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(webhookSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        String signature = HexFormat.of().formatHex(
                mac.doFinal((timestamp + "." + payload).getBytes(StandardCharsets.UTF_8)));
        return "t=" + timestamp + ",v1=" + signature;
    }

    protected String webhookEvent(String type, Map<String, Object> dataObject) throws Exception {
        Map<String, Object> event = Map.of(
                "id", "evt_" + EVENT_SEQUENCE.incrementAndGet() + "_" + UUID.randomUUID(),
                "object", "event",
                "type", type,
                "created", System.currentTimeMillis() / 1000,
                "data", Map.of("object", dataObject));
        return objectMapper.writeValueAsString(event);
    }

    protected String webhookEvent(String eventId, String type, Map<String, Object> dataObject) throws Exception {
        Map<String, Object> event = Map.of(
                "id", eventId,
                "object", "event",
                "type", type,
                "created", System.currentTimeMillis() / 1000,
                "data", Map.of("object", dataObject));
        return objectMapper.writeValueAsString(event);
    }

    protected int postWebhook(String payload, String signature) throws Exception {
        return mockMvc.perform(post("/api/webhooks/stripe")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Stripe-Signature", signature)
                        .content(payload))
                .andReturn().getResponse().getStatus();
    }

    protected int postSignedWebhook(String payload) throws Exception {
        return postWebhook(payload, signStripePayload(payload));
    }

    protected MvcResult getJson(String url, String token) throws Exception {
        var request = get(url);
        if (token != null) {
            request = request.header("Authorization", "Bearer " + token);
        }
        return mockMvc.perform(request).andReturn();
    }

    protected MvcResult patchJson(String url, String token, Object body) throws Exception {
        var request = patch(url).header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON);
        if (body != null) {
            request = request.content(objectMapper.writeValueAsString(body));
        }
        return mockMvc.perform(request).andReturn();
    }

    protected int postRaw(String url, String token, Object body) throws Exception {
        var request = post(url).contentType(MediaType.APPLICATION_JSON);
        if (token != null) {
            request = request.header("Authorization", "Bearer " + token);
        }
        if (body != null) {
            request = request.content(objectMapper.writeValueAsString(body));
        }
        return mockMvc.perform(request).andReturn().getResponse().getStatus();
    }

    protected Map<String, Object> completedSession(PaymentKind kind, UUID referenceId, String paymentId) {
        Map<String, Object> metadata = new java.util.HashMap<>();
        metadata.put("paymentId", paymentId);
        metadata.put("kind", kind.name());
        metadata.put("referenceId", referenceId.toString());
        String prefix = kind.name() + "_" + referenceId;
        Map<String, Object> session = new java.util.HashMap<>();
        session.put("id", "cs_" + prefix);
        session.put("object", "checkout.session");
        session.put("payment_intent", "pi_" + prefix);
        session.put("metadata", metadata);
        return session;
    }

    protected Map<String, Object> paymentObject(PaymentKind kind, UUID referenceId, String paymentId) {
        Map<String, Object> metadata = new java.util.HashMap<>();
        metadata.put("paymentId", paymentId);
        metadata.put("kind", kind.name());
        metadata.put("referenceId", referenceId.toString());
        Map<String, Object> intent = new java.util.HashMap<>();
        String prefix = kind.name() + "_" + referenceId;
        intent.put("id", "pi_" + prefix);
        intent.put("object", "payment_intent");
        intent.put("metadata", metadata);
        return intent;
    }

    protected List<String> roles(String... roles) {
        return new ArrayList<>(List.of(roles));
    }

    /**
     * Returns the payer's seller-approved access token after registering with SELLER role.
     */
    protected String sellerToken(String email) throws Exception {
        JsonNode user = register(email, "Seller", roles("BUYER", "SELLER"));
        String admin = adminToken();
        approveUser(admin, user.path("id").asText());
        return login(email);
    }

    protected String lenderToken(String email) throws Exception {
        JsonNode user = register(email, "Lender", roles("BUYER", "LENDER"));
        String admin = adminToken();
        approveUser(admin, user.path("id").asText());
        return login(email);
    }

    protected UUID paymentIdForReference(UUID referenceId, PaymentKind kind) {
        String column = kind == PaymentKind.ORDER ? "order_id" : "rental_id";
        return jdbcTemplate.queryForObject(
                "SELECT id FROM payment WHERE " + column + " = ? AND kind = ?",
                UUID.class, referenceId, kind.name());
    }
}
