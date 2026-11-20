package cn.edu.qhucraft.catalog.web;

import cn.edu.qhucraft.catalog.web.AdminCatalogDtos.CategoryWrite;
import cn.edu.qhucraft.catalog.web.AdminCatalogDtos.ProductWrite;
import cn.edu.qhucraft.catalog.web.AdminCatalogDtos.ProductCreate;
import cn.edu.qhucraft.catalog.web.AdminCatalogDtos.SkuWrite;
import cn.edu.qhucraft.catalog.web.AdminCatalogDtos.StatusUpdate;
import cn.edu.qhucraft.catalog.web.AdminCatalogDtos.StockAdjustment;
import cn.edu.qhucraft.common.ApiResponse;
import cn.edu.qhucraft.common.NotImplementedFeature;
import jakarta.validation.Valid;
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
 * Admin catalog write API. All endpoints deferred to owner WRH.
 */
@RestController
@RequestMapping("/api/v1/admin")
public class AdminCatalogApiController {

    private static final String OWNER = "WRH";

    @GetMapping("/products")
    public ApiResponse<Object> listProducts(@RequestParam(defaultValue = "1") int page,
                                            @RequestParam(defaultValue = "12") int size) {
        // TODO WRH: admin product listing with pageable validation (max 100).
        throw new NotImplementedFeature(OWNER, "后台商品列表");
    }

    @PostMapping("/products")
    public ApiResponse<Object> createProduct(@Valid @RequestBody ProductCreate request) {
        // TODO WRH: create product, initial SKU and images in one transaction; initial stock is zero.
        throw new NotImplementedFeature(OWNER, "后台创建商品");
    }

    @PutMapping("/products/{id}")
    public ApiResponse<Object> updateProduct(@PathVariable long id, @Valid @RequestBody ProductWrite request) {
        // TODO WRH: update product metadata only; stock changes go through SKU stock-adjustments.
        throw new NotImplementedFeature(OWNER, "后台更新商品");
    }

    @PatchMapping("/products/{id}/status")
    public ApiResponse<Object> updateStatus(@PathVariable long id, @Valid @RequestBody StatusUpdate request) {
        // TODO WRH: on publish, verify at least one active SKU exists; immutable status history.
        throw new NotImplementedFeature(OWNER, "后台商品上下架");
    }

    @PostMapping("/products/{id}/skus")
    public ApiResponse<Object> createSku(@PathVariable long id, @Valid @RequestBody SkuWrite request) {
        // TODO WRH: create SKU under product; unique skuCode/variantCode; price > 0, initial stock zero.
        throw new NotImplementedFeature(OWNER, "后台创建SKU");
    }

    @PatchMapping("/skus/{id}")
    public ApiResponse<Object> updateSku(@PathVariable long id, @Valid @RequestBody SkuWrite request) {
        // TODO WRH: update SKU spec/price; stock must NOT be changed here.
        throw new NotImplementedFeature(OWNER, "后台更新SKU");
    }

    @PostMapping("/skus/{id}/stock-adjustments")
    public ApiResponse<Object> adjustStock(@PathVariable long id, @Valid @RequestBody StockAdjustment request) {
        // TODO WRH: apply delta with a conditional update and record the reason in application audit logs.
        throw new NotImplementedFeature(OWNER, "后台库存调整");
    }

    @PostMapping("/products/{id}/images")
    public ApiResponse<Object> uploadImage(@PathVariable long id, @RequestPart("file") MultipartFile file) {
        // TODO WRH: validate image file format/size, sanitize filename, store under controlled path.
        throw new NotImplementedFeature(OWNER, "后台商品图片上传");
    }

    @PutMapping("/categories/{id}")
    public ApiResponse<Object> updateCategory(@PathVariable long id, @Valid @RequestBody CategoryWrite request) {
        // TODO WRH: category update; enforce acyclicity (parent must not be descendant of self).
        throw new NotImplementedFeature(OWNER, "后台更新分类");
    }
}
