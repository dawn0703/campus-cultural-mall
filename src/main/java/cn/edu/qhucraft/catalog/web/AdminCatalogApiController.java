package cn.edu.qhucraft.catalog.web;

import cn.edu.qhucraft.catalog.application.AdminCatalogService;
import cn.edu.qhucraft.catalog.application.AdminCatalogViews.AdminProductView;
import cn.edu.qhucraft.catalog.web.AdminCatalogDtos.CategoryWrite;
import cn.edu.qhucraft.catalog.web.AdminCatalogDtos.ImageOrder;
import cn.edu.qhucraft.catalog.web.AdminCatalogDtos.ProductWrite;
import cn.edu.qhucraft.catalog.web.AdminCatalogDtos.ProductCreate;
import cn.edu.qhucraft.catalog.web.AdminCatalogDtos.SkuWrite;
import cn.edu.qhucraft.catalog.web.AdminCatalogDtos.StatusUpdate;
import cn.edu.qhucraft.catalog.web.AdminCatalogDtos.StockAdjustment;
import cn.edu.qhucraft.common.ApiResponse;
import cn.edu.qhucraft.common.NotImplementedFeature;
import cn.edu.qhucraft.common.PageResult;
import jakarta.validation.Valid;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Admin catalog write API。mysql profile 下由 AdminCatalogService 提供真实写能力；
 * scaffold 模式无 Service Bean，兜底返回 501 占位。后台列表查询随 W05 页面阶段实现。
 */
@RestController
@RequestMapping("/api/v1/admin")
public class AdminCatalogApiController {

    private static final String OWNER = "WRH";

    private final ObjectProvider<AdminCatalogService> serviceProvider;

    public AdminCatalogApiController(ObjectProvider<AdminCatalogService> serviceProvider) {
        this.serviceProvider = serviceProvider;
    }

    private AdminCatalogService service() {
        AdminCatalogService service = serviceProvider.getIfAvailable();
        if (service == null) {
            throw new NotImplementedFeature(OWNER, "后台商品管理");
        }
        return service;
    }

    @GetMapping("/products")
    public ApiResponse<PageResult<AdminProductView>> listProducts(@RequestParam(defaultValue = "1") int page,
                                                                   @RequestParam(defaultValue = "12") int size,
                                                                   @RequestParam(required = false) String keyword,
                                                                   @RequestParam(required = false) String status) {
        return ApiResponse.ok(service().listProducts(page, size, keyword, status));
    }

    @PostMapping("/products")
    public ApiResponse<Object> createProduct(@Valid @RequestBody ProductCreate request) {
        return ApiResponse.ok(service().createProduct(request));
    }

    @PutMapping("/products/{id}")
    public ApiResponse<Object> updateProduct(@PathVariable long id, @Valid @RequestBody ProductWrite request) {
        return ApiResponse.ok(service().updateProduct(id, request));
    }

    @PatchMapping("/products/{id}/status")
    public ApiResponse<Object> updateStatus(@PathVariable long id, @Valid @RequestBody StatusUpdate request) {
        return ApiResponse.ok(service().updateStatus(id, request));
    }

    @PostMapping("/products/{id}/skus")
    public ApiResponse<Object> createSku(@PathVariable long id, @Valid @RequestBody SkuWrite request) {
        return ApiResponse.ok(service().createSku(id, request));
    }

    @PatchMapping("/skus/{id}")
    public ApiResponse<Object> updateSku(@PathVariable long id, @Valid @RequestBody SkuWrite request) {
        return ApiResponse.ok(service().updateSku(id, request));
    }

    @PostMapping("/skus/{id}/stock-adjustments")
    public ApiResponse<Object> adjustStock(@PathVariable long id, @Valid @RequestBody StockAdjustment request) {
        return ApiResponse.ok(service().adjustStock(id, request));
    }

    @PostMapping("/products/{id}/images")
    public ApiResponse<Object> uploadImage(@PathVariable long id, @RequestPart("file") MultipartFile file) {
        return ApiResponse.ok(service().uploadImage(id, file));
    }

    @PutMapping("/products/{productId}/images/{imageId}")
    public ApiResponse<Object> replaceImage(@PathVariable long productId, @PathVariable long imageId,
                                            @RequestPart("file") MultipartFile file) {
        return ApiResponse.ok(service().replaceImage(productId, imageId, file));
    }

    @DeleteMapping("/products/{productId}/images/{imageId}")
    public ApiResponse<Void> deleteImage(@PathVariable long productId, @PathVariable long imageId) {
        service().deleteImage(productId, imageId);
        return ApiResponse.ok(null);
    }

    @PutMapping("/products/{id}/images/order")
    public ApiResponse<Object> reorderImages(@PathVariable long id, @Valid @RequestBody ImageOrder request) {
        return ApiResponse.ok(service().reorderImages(id, request));
    }

    @PutMapping("/categories/{id}")
    public ApiResponse<Object> updateCategory(@PathVariable long id, @Valid @RequestBody CategoryWrite request) {
        return ApiResponse.ok(service().updateCategory(id, request));
    }

    @GetMapping("/categories")
    public ApiResponse<Object> listCategories() {
        return ApiResponse.ok(service().listCategoriesAdmin());
    }

    @PostMapping("/categories")
    public ApiResponse<Object> createCategory(@Valid @RequestBody CategoryWrite request) {
        return ApiResponse.ok(service().createCategory(request));
    }
}
