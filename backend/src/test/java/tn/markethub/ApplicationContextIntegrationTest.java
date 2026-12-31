package tn.markethub;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ApplicationContextIntegrationTest extends AbstractIntegrationTest {

    @Test
    void contextStartsAndPublicCatalogIsAvailable() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/categories"))
                .andExpect(status().isOk())
                .andReturn();
        assertTrue(result.getResponse().getContentAsString().contains("electronique"));
        assertFalse(adminToken().isBlank());
        assertEquals(6, jdbcTemplate.queryForObject("SELECT count(*) FROM category", Integer.class));
    }
}
