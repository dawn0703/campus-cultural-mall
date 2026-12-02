package cn.edu.qhucraft.catalog;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 页面路由脚手架测试：scaffold 模式下无业务 Service Bean，购物车/收藏/后台页面返回占位页；
 * 路由安全由安全配置拦截。真实数据渲染与连库验收留待 mysql profile 环境。
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("scaffold")
class CatalogPageScaffoldTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void anyoneCanBrowseStudyBooksAndReadOriginalSamples() throws Exception {
        var page = mockMvc.perform(get("/products/study"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("青园研习社")))
                .andExpect(content().string(containsString("¥0.00")))
                .andExpect(content().string(containsString("2024 ICPC 世界总决赛题册")))
                .andExpect(content().string(containsString("官方样卷")))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("资料整理计划"))))
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        for (String slug : java.util.List.of("asc", "acm", "cet4", "cet6")) {
            String url = "/products/study/samples/" + slug;
            org.junit.jupiter.api.Assertions.assertTrue(page.contains(url), "Missing sample link: " + slug);
            mockMvc.perform(get(url))
                    .andExpect(status().isOk())
                    .andExpect(content().contentType("text/plain;charset=UTF-8"))
                    .andExpect(content().string(containsString("原创样章")));
        }
        mockMvc.perform(get("/products/study/samples/unknown")).andExpect(status().isNotFound());
        mockMvc.perform(get("/products/study/files/asc/2099.pdf")).andExpect(status().isNotFound());
    }

    @Test
    void anonymousCartPageIsUnauthorized() throws Exception {
        mockMvc.perform(get("/cart")).andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(username = "member1", roles = "MEMBER")
    void memberCartPageRendersPlaceholder() throws Exception {
        mockMvc.perform(get("/cart"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("开发模块")));
    }

    @Test
    @WithMockUser(username = "member1", roles = "MEMBER")
    void memberFavoritesPageRendersPlaceholder() throws Exception {
        mockMvc.perform(get("/favorites"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("开发模块")));
    }

    @Test
    @WithMockUser(username = "member1", roles = "MEMBER")
    void memberCannotOpenAdminProductPage() throws Exception {
        mockMvc.perform(get("/admin/products")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "admin1", roles = "ADMIN")
    void adminProductPageRendersPlaceholder() throws Exception {
        mockMvc.perform(get("/admin/products"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("开发模块")));
    }
}
