package cn.edu.qhucraft.catalog.web;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.List;

/**
 * Development module workspaces. These are NOT finished shopping screens.
 * No direct SQL from pages; data must come from future services.
 */
@Controller
public class CatalogPageController {

    private static final String OWNER = "WRH";

    @GetMapping("/products")
    public String products(Model model) {
        return module(model, "商品浏览（开发模块）",
                List.of("分类筛选", "形态筛选", "关键词搜索", "分页与排序白名单"),
                List.of("GET /api/v1/categories", "GET /api/v1/product-forms", "GET /api/v1/products"));
    }

    @GetMapping("/products/{id}")
    public String productDetail(@PathVariable long id, Model model) {
        return module(model, "商品详情（开发模块）",
                List.of("SKU 规格与价格", "库存展示", "商品图片", "加入购物车/收藏入口"),
                List.of("GET /api/v1/products/{id}"));
    }

    @GetMapping("/cart")
    public String cart(Model model) {
        return module(model, "购物车（开发模块）",
                List.of("购物车列表", "数量修改", "删除", "可用性提示"),
                List.of("GET /api/v1/cart", "POST /api/v1/cart/items", "PATCH /api/v1/cart/items/{id}", "DELETE /api/v1/cart/items/{id}"));
    }

    @GetMapping("/favorites")
    public String favorites(Model model) {
        return module(model, "收藏夹（开发模块）",
                List.of("收藏列表", "添加收藏", "取消收藏"),
                List.of("GET /api/v1/favorites", "PUT /api/v1/favorites/{productId}", "DELETE /api/v1/favorites/{productId}"));
    }

    @GetMapping("/admin/products")
    public String adminProducts(Model model) {
        return module(model, "后台商品管理（开发模块）",
                List.of("商品创建/更新", "上下架（发布前校验活跃SKU）", "SKU 管理", "库存增减与原因", "图片上传校验", "分类维护（防环）"),
                List.of("GET /api/v1/admin/products", "POST /api/v1/admin/products", "PUT /api/v1/admin/products/{id}",
                        "PATCH /api/v1/admin/products/{id}/status", "POST /api/v1/admin/products/{id}/skus",
                        "PATCH /api/v1/admin/skus/{id}", "POST /api/v1/admin/skus/{id}/stock-adjustments",
                        "POST /api/v1/admin/products/{id}/images", "PUT /api/v1/admin/categories/{id}"));
    }

    private String module(Model model, String title, List<String> features, List<String> endpoints) {
        model.addAttribute("title", title);
        model.addAttribute("owner", OWNER);
        model.addAttribute("features", features);
        model.addAttribute("endpoints", endpoints);
        return "module";
    }
}
