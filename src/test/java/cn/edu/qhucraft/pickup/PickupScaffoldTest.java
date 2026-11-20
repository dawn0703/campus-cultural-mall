package cn.edu.qhucraft.pickup;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Scaffold-level MockMvc checks. Uses Spring Security test users only; no seeded accounts.
 */
@SpringBootTest
@AutoConfigureMockMvc
class PickupScaffoldTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void anonymousPickupReturns401() throws Exception {
        mockMvc.perform(get("/api/v1/pickup-points"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void memberPickupReturns501() throws Exception {
        mockMvc.perform(get("/api/v1/pickup-points").with(user("member").roles("MEMBER")))
                .andExpect(status().isNotImplemented());
    }

    @Test
    void memberAdminOrdersReturns403() throws Exception {
        mockMvc.perform(get("/api/v1/admin/orders").with(user("member").roles("MEMBER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void staffAdminOrdersReturns501() throws Exception {
        mockMvc.perform(get("/api/v1/admin/orders").with(user("staff").roles("STAFF")))
                .andExpect(status().isNotImplemented());
    }

    @Test
    void staffAdminPickupPointsReturns403() throws Exception {
        mockMvc.perform(get("/api/v1/admin/pickup-points").with(user("staff").roles("STAFF")))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminAdminPickupPointsReturns501() throws Exception {
        mockMvc.perform(get("/api/v1/admin/pickup-points").with(user("admin").roles("ADMIN")))
                .andExpect(status().isNotImplemented());
    }

    @Test
    void staffVerifyWithCsrfReturns501() throws Exception {
        mockMvc.perform(post("/api/v1/admin/pickup/verify")
                        .with(user("staff").roles("STAFF"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pickupCode\":\"ABC123DEF456\",\"confirmPaid\":true}"))
                .andExpect(status().isNotImplemented());
    }

    @Test
    void staffVerifyWithoutCsrfReturns403() throws Exception {
        mockMvc.perform(post("/api/v1/admin/pickup/verify")
                        .with(user("staff").roles("STAFF"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pickupCode\":\"ABC123DEF456\",\"confirmPaid\":true}"))
                .andExpect(status().isForbidden());
    }
}
