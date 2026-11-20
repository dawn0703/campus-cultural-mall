package cn.edu.qhucraft.catalog.web;

import cn.edu.qhucraft.catalog.application.CatalogDtos.CategoryView;
import cn.edu.qhucraft.catalog.application.CatalogDtos.ProductDetail;
import cn.edu.qhucraft.catalog.application.CatalogDtos.ProductFormView;
import cn.edu.qhucraft.catalog.application.CatalogDtos.ProductSummary;
import cn.edu.qhucraft.common.ApiResponse;
import cn.edu.qhucraft.common.NotImplementedFeature;
import cn.edu.qhucraft.common.PageResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Public catalog read API. All endpoints deferred to owner WRH.
 */
@RestController
@RequestMapping("/api/v1")
public class CatalogApiController {

    private static final String OWNER = "WRH";

    @GetMapping("/categories")
    public ApiResponse<List<CategoryView>> categories(@RequestParam(defaultValue = "false") boolean includeEmpty) {
        // TODO WRH: real category tree query; includeEmpty must filter empty categories.
        throw new NotImplementedFeature(OWNER, "分类列表");
    }

    @GetMapping("/product-forms")
    public ApiResponse<List<ProductFormView>> forms() {
        // TODO WRH: real product form dictionary query (no fake dictionary).
        throw new NotImplementedFeature(OWNER, "商品形态列表");
    }

    @GetMapping("/products")
    public ApiResponse<PageResult<ProductSummary>> products(
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) Long formId,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "12") int size,
            @RequestParam(required = false) String sort) {
        // TODO WRH: pageable defaults page=1,size=12,max=100 validation.
        // TODO WRH: sort whitelist (e.g. price_asc, price_desc, newest) to prevent injection.
        throw new NotImplementedFeature(OWNER, "商品列表");
    }

    @GetMapping("/products/{id}")
    public ApiResponse<ProductDetail> product(@PathVariable long id) {
        // TODO WRH: real product detail with SKUs and images; 404 when missing.
        throw new NotImplementedFeature(OWNER, "商品详情");
    }
}
