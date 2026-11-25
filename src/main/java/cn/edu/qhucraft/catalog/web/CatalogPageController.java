package cn.edu.qhucraft.catalog.web;

import cn.edu.qhucraft.cart.application.CartService;
import cn.edu.qhucraft.favorite.application.FavoriteService;
import cn.edu.qhucraft.catalog.application.AdminCatalogService;
import cn.edu.qhucraft.catalog.application.CatalogService;
import cn.edu.qhucraft.common.DomainException;
import cn.edu.qhucraft.common.security.CurrentSession;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

/**
 * catalog 模块页面入口。mysql profile 下由 Service 提供真实列表/详情；
 * scaffold 模式无 Service Bean，返回模块占位页。页面不直连数据库。
 */
@Controller
public class CatalogPageController {

    private static final String OWNER = "WRH";

    private final ObjectProvider<CatalogService> serviceProvider;
    private final ObjectProvider<AdminCatalogService> adminServiceProvider;
    private final ObjectProvider<CartService> cartServiceProvider;
    private final ObjectProvider<FavoriteService> favoriteServiceProvider;

    public CatalogPageController(ObjectProvider<CatalogService> serviceProvider,
                                 ObjectProvider<AdminCatalogService> adminServiceProvider,
                                 ObjectProvider<CartService> cartServiceProvider,
                                 ObjectProvider<FavoriteService> favoriteServiceProvider) {
        this.serviceProvider = serviceProvider;
        this.adminServiceProvider = adminServiceProvider;
        this.cartServiceProvider = cartServiceProvider;
        this.favoriteServiceProvider = favoriteServiceProvider;
    }

    @GetMapping("/products")
    public String products(@RequestParam(required = false) Long categoryId,
                           @RequestParam(required = false) Long formId,
                           @RequestParam(required = false) String keyword,
                           @RequestParam(defaultValue = "1") int page,
                           @RequestParam(defaultValue = "12") int size,
                           @RequestParam(required = false) String sort,
                           Model model) {
        CatalogService service = serviceProvider.getIfAvailable();
        if (service == null) {
            return module(model, "商品浏览（开发模块）",
                    List.of("分类筛选", "形态筛选", "关键词搜索", "分页与排序白名单"),
                    List.of("GET /api/v1/categories", "GET /api/v1/product-forms", "GET /api/v1/products"));
        }
        model.addAttribute("categories", service.listCategories(false));
        model.addAttribute("forms", service.listForms());
        model.addAttribute("page", service.listProducts(categoryId, formId, keyword, page, size, sort));
        model.addAttribute("categoryId", categoryId);
        model.addAttribute("formId", formId);
        model.addAttribute("keyword", keyword);
        model.addAttribute("sort", sort);
        return "catalog/products";
    }

    @GetMapping("/products/{id}")
    public String productDetail(@PathVariable long id, Model model) {
        CatalogService service = serviceProvider.getIfAvailable();
        if (service == null) {
            return module(model, "商品详情（开发模块）",
                    List.of("SKU 规格与价格", "库存展示", "商品图片", "加入购物车/收藏入口"),
                    List.of("GET /api/v1/products/{id}"));
        }
        try {
            model.addAttribute("detail", service.getProduct(id));
        } catch (DomainException e) {
            model.addAttribute("notFound", true);
        }
        return "catalog/product-detail";
    }

    @GetMapping("/cart")
    public String cart(Model model) {
        CartService cart = cartServiceProvider.getIfAvailable();
        if (cart == null) {
            return module(model, "购物车（开发模块）",
                    List.of("购物车列表", "数量修改", "删除", "可用性提示"),
                    List.of("GET /api/v1/cart", "POST /api/v1/cart/items", "PATCH /api/v1/cart/items/{id}", "DELETE /api/v1/cart/items/{id}"));
        }
        long userId = CurrentSession.require().id();
        model.addAttribute("items", cart.list(userId));
        return "catalog/cart";
    }

    @GetMapping("/favorites")
    public String favorites(@RequestParam(defaultValue = "1") int page,
                            @RequestParam(defaultValue = "12") int size,
                            Model model) {
        FavoriteService favorite = favoriteServiceProvider.getIfAvailable();
        if (favorite == null) {
            return module(model, "收藏夹（开发模块）",
                    List.of("收藏列表", "添加收藏", "取消收藏"),
                    List.of("GET /api/v1/favorites", "PUT /api/v1/favorites/{productId}", "DELETE /api/v1/favorites/{productId}"));
        }
        long userId = CurrentSession.require().id();
        model.addAttribute("page", favorite.list(userId, page, size));
        return "catalog/favorites";
    }

    @GetMapping("/admin/products")
    public String adminProducts(@RequestParam(defaultValue = "1") int page,
                                @RequestParam(defaultValue = "12") int size,
                                @RequestParam(required = false) String keyword,
                                @RequestParam(required = false) String status,
                                Model model) {
        AdminCatalogService admin = adminServiceProvider.getIfAvailable();
        if (admin == null) {
            return module(model, "后台商品管理（开发模块）",
                    List.of("商品创建/更新", "上下架（发布前校验活跃SKU）", "SKU 管理", "库存增减与原因", "图片上传校验", "分类维护（防环）"),
                    List.of("GET /api/v1/admin/products", "POST /api/v1/admin/products", "PUT /api/v1/admin/products/{id}",
                            "PATCH /api/v1/admin/products/{id}/status", "POST /api/v1/admin/products/{id}/skus",
                            "PATCH /api/v1/admin/skus/{id}", "POST /api/v1/admin/skus/{id}/stock-adjustments",
                            "POST /api/v1/admin/products/{id}/images", "PUT /api/v1/admin/categories/{id}"));
        }
        model.addAttribute("page", admin.listProducts(page, size, keyword, status));
        model.addAttribute("keyword", keyword);
        model.addAttribute("status", status);
        return "catalog/admin-products";
    }

    @GetMapping("/admin/products/new")
    public String adminProductNew(Model model) {
        AdminCatalogService admin = adminServiceProvider.getIfAvailable();
        if (admin == null) {
            return module(model, "后台商品管理（开发模块）",
                    List.of("商品创建", "初始 SKU", "图片上传"),
                    List.of("POST /api/v1/admin/products"));
        }
        model.addAttribute("categories", serviceProvider.getIfAvailable().listCategories(false));
        model.addAttribute("forms", serviceProvider.getIfAvailable().listForms());
        return "catalog/admin-product-edit";
    }

    @GetMapping("/admin/products/{id}/edit")
    public String adminProductEdit(@PathVariable long id, Model model) {
        AdminCatalogService admin = adminServiceProvider.getIfAvailable();
        if (admin == null) {
            return module(model, "后台商品管理（开发模块）",
                    List.of("商品更新", "上下架", "SKU 管理", "库存调整", "图片上传"),
                    List.of("PUT /api/v1/admin/products/{id}", "PATCH /api/v1/admin/products/{id}/status"));
        }
        model.addAttribute("detail", admin.getProduct(id));
        model.addAttribute("categories", serviceProvider.getIfAvailable().listCategories(false));
        model.addAttribute("forms", serviceProvider.getIfAvailable().listForms());
        return "catalog/admin-product-edit";
    }

    @GetMapping("/admin/categories")
    public String adminCategories(Model model) {
        AdminCatalogService admin = adminServiceProvider.getIfAvailable();
        if (admin == null) {
            return module(model, "后台分类管理（开发模块）",
                    List.of("分类新增/编辑", "父子两级与环路校验"),
                    List.of("GET /api/v1/admin/categories", "POST /api/v1/admin/categories",
                            "PUT /api/v1/admin/categories/{id}"));
        }
        model.addAttribute("categories", admin.listCategoriesAdmin());
        return "catalog/admin-categories";
    }

    private String module(Model model, String title, List<String> features, List<String> endpoints) {
        model.addAttribute("title", title);
        model.addAttribute("owner", OWNER);
        model.addAttribute("features", features);
        model.addAttribute("endpoints", endpoints);
        return "module";
    }
}
