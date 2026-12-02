package cn.edu.qhucraft.catalog.web;

import cn.edu.qhucraft.catalog.application.CatalogDtos.CategoryView;
import cn.edu.qhucraft.catalog.application.CatalogDtos.ProductDetail;
import cn.edu.qhucraft.catalog.application.CatalogDtos.ProductFormView;
import cn.edu.qhucraft.catalog.application.CatalogDtos.ProductSummary;
import cn.edu.qhucraft.catalog.application.CatalogService;
import cn.edu.qhucraft.common.ApiResponse;
import cn.edu.qhucraft.common.NotImplementedFeature;
import cn.edu.qhucraft.common.PageResult;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 公开商品目录读 API。mysql profile 下由 CatalogService 提供真实数据；
 * scaffold 模式无 Service Bean，兜底返回 501 占位。
 */
@RestController
@RequestMapping("/api/v1")
public class CatalogApiController {

    private static final String OWNER = "WRH";

    private final ObjectProvider<CatalogService> serviceProvider;

    public CatalogApiController(ObjectProvider<CatalogService> serviceProvider) {
        this.serviceProvider = serviceProvider;
    }

    private CatalogService service() {
        CatalogService service = serviceProvider.getIfAvailable();
        if (service == null) {
            throw new NotImplementedFeature(OWNER, "商品目录");
        }
        return service;
    }

    @GetMapping("/categories")
    public ApiResponse<List<CategoryView>> categories(@RequestParam(defaultValue = "false") boolean includeEmpty) {
        return ApiResponse.ok(service().listCategories(includeEmpty));
    }

    @GetMapping("/product-forms")
    public ApiResponse<List<ProductFormView>> forms() {
        return ApiResponse.ok(service().listForms());
    }

    @GetMapping("/storefront-forms")
    public ApiResponse<List<CategoryView>> storefrontForms() {
        return ApiResponse.ok(service().listStorefrontForms());
    }

    @GetMapping("/products")
    public ApiResponse<PageResult<ProductSummary>> products(
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) Long formId,
            @RequestParam(required = false) Long formCategoryId,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "12") int size,
            @RequestParam(required = false) String sort) {
        return ApiResponse.ok(service().listProducts(categoryId, formId, formCategoryId, keyword, page, size, sort));
    }

    @GetMapping("/products/{id}")
    public ApiResponse<ProductDetail> product(@PathVariable long id) {
        return ApiResponse.ok(service().getProduct(id));
    }
}
