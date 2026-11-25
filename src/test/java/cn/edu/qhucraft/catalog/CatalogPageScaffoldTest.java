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
