package cn.edu.qhucraft.catalog;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Scaffold smoke test: verifies deferred endpoints return 501 and security rules hold.
 * No business implementation is exercised.
 */
@SpringBootTest
@AutoConfigureMockMvc
class CatalogScaffoldTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void publicProductsReturns501() throws Exception {
        mockMvc.perform(get("/api/v1/products"))
                .andExpect(status().isNotImplemented());
    }

    @Test
    void anonymousCartReturns401() throws Exception {
        mockMvc.perform(get("/api/v1/cart"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(username = "member1", roles = "MEMBER")
    void memberCartReturns501() throws Exception {
        mockMvc.perform(get("/api/v1/cart"))
                .andExpect(status().isNotImplemented());
    }

    @Test
    @WithMockUser(username = "member1", roles = "MEMBER")
    void memberAdminProductsReturns403() throws Exception {
        mockMvc.perform(get("/api/v1/admin/products"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "admin1", roles = "ADMIN")
    void adminAdminProductsReturns501() throws Exception {
        mockMvc.perform(get("/api/v1/admin/products"))
                .andExpect(status().isNotImplemented());
    }
}
