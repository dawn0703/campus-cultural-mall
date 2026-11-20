package cn.edu.qhucraft;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.mock.web.MockHttpSession;
import com.fasterxml.jackson.databind.ObjectMapper;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Verifies the boundaries that must remain safe while business modules are unfinished. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("scaffold")
class ScaffoldBoundaryTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;

    @Test
    void csrfEndpointProvidesAUsableTokenContract() throws Exception {
        MvcResult result = mvc.perform(get("/api/v1/csrf")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.token").isNotEmpty())
                .andExpect(jsonPath("$.data.headerName").isNotEmpty()).andReturn();
        var data = mapper.readTree(result.getResponse().getContentAsString()).get("data");
        var request = post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .header(data.get("headerName").asText(), data.get("token").asText())
                .content("{\"username\":\"demo\",\"password\":\"demo\"}");
        if (result.getResponse().getCookies().length > 0) request.cookie(result.getResponse().getCookies());
        if (result.getRequest().getSession(false) instanceof MockHttpSession session) request.session(session);
        mvc.perform(request).andExpect(status().isNotImplemented());
    }

    @Test
    @WithMockUser(roles = "STAFF")
    void pickupStaffCannotOpenTheProductAdminPage() throws Exception {
        mvc.perform(get("/admin/products")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void skuMetadataUpdateDoesNotAcceptAnOverwritingStockField() throws Exception {
        mvc.perform(patch("/api/v1/admin/skus/1").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"skuCode":"A","variantCode":"BLUE","specLabel":"蓝色","price":"12.00","status":"ACTIVE","stock":999}
                        """)).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_ARGUMENT"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void skuPriceMustBePositive() throws Exception {
        mvc.perform(patch("/api/v1/admin/skus/1").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"skuCode":"A","variantCode":"BLUE","specLabel":"蓝色","price":"0.00","status":"ACTIVE"}
                        """)).andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(roles = "STAFF")
    void pickupRequiresExplicitConfirmationOfOfflinePayment() throws Exception {
        mvc.perform(post("/api/v1/admin/pickup/verify").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"pickupCode\":\"TEST12345678\",\"confirmPaid\":false}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deferredPublicCatalogClearlyReportsItsOwner() throws Exception {
        mvc.perform(get("/api/v1/products")).andExpect(status().isNotImplemented())
                .andExpect(jsonPath("$.code").value("NOT_IMPLEMENTED"))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("WRH")));
    }
}
