package tn.markethub;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SecurityIntegrationTest extends AbstractIntegrationTest {

    @Test
    void unauthenticatedRequestGets401ProblemJson() throws Exception {
        mockMvc.perform(get("/api/cart"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("\"status\":401")));
    }

    @Test
    void buyerCannotUseSellerEndpoints() throws Exception {
        String email = uniqueEmail("buyer");
        register(email, "Buyer", roles("BUYER"));
        String token = login(email);
        mockMvc.perform(post("/api/seller/shops")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Forbidden shop\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void sellerIsBlockedUntilAnAdministratorApprovesTheAccount() throws Exception {
        String email = uniqueEmail("pending-seller");
        JsonNode user = register(email, "Pending Seller", roles("BUYER", "SELLER"));
        String pendingToken = login(email);
        mockMvc.perform(post("/api/seller/shops")
                        .header("Authorization", "Bearer " + pendingToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Not yet approved\"}"))
                .andExpect(status().isForbidden());

        approveUser(adminToken(), user.path("id").asText());
        String approvedToken = login(email);
        mockMvc.perform(post("/api/seller/shops")
                        .header("Authorization", "Bearer " + approvedToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Approved shop\"}"))
                .andExpect(status().isCreated());
    }

    @Test
    void userCannotReadAnotherUsersOrder() throws Exception {
        String sellerToken = sellerToken(uniqueEmail("seller"));
        JsonNode shop = createShop(sellerToken, "Ownership Shop");
        JsonNode product = createProduct(sellerToken, shop.path("id").asText(),
                categoryIdBySlug("electronique"), "Owned item", 5000, 5);
        String buyerAEmail = uniqueEmail("buyer-a");
        register(buyerAEmail, "Buyer A", roles("BUYER"));
        String buyerAToken = login(buyerAEmail);
        postJson("/api/cart", buyerAToken,
                Map.of("productId", product.path("id").asText(), "quantity", 1));

        String orderPayload = objectMapper.writeValueAsString(Map.of("termsAccepted", true));
        MvcResult orderResult = mockMvc.perform(post("/api/orders")
                        .header("Authorization", "Bearer " + buyerAToken)
                        .contentType(MediaType.APPLICATION_JSON).content(orderPayload))
                .andExpect(status().isCreated()).andReturn();
        String orderId = objectMapper.readTree(orderResult.getResponse().getContentAsString())
                .path("orderId").asText();

        String buyerBEmail = uniqueEmail("buyer-b");
        register(buyerBEmail, "Buyer B", roles("BUYER"));
        String buyerBToken = login(buyerBEmail);
        mockMvc.perform(get("/api/orders/" + orderId)
                        .header("Authorization", "Bearer " + buyerBToken))
                .andExpect(status().isForbidden());

        MvcResult own = getJson("/api/orders/" + orderId, buyerAToken);
        assertEquals(200, own.getResponse().getStatus());
        assertTrue(own.getResponse().getContentAsString().contains("PENDING_PAYMENT"));
    }

    @Test
    void wrongPasswordIsRejected() throws Exception {
        String email = uniqueEmail("badpass");
        register(email, "Bad Pass", roles("BUYER"));
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"WrongPassword1!\"}"))
                .andExpect(status().isUnauthorized());
    }
}
