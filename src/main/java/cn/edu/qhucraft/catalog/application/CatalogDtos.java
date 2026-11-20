package cn.edu.qhucraft.catalog.application;

import java.math.BigDecimal;
import java.util.List;

public final class CatalogDtos {
    private CatalogDtos() {}

    public record CategoryView(Long id, Long parentId, String name, String code) {}

    public record ProductFormView(Long id, String name, String code) {}

    public record ProductSummary(Long id, String name, String minPrice, Long categoryId, Long formId) {}

    public record SkuView(Long id, String skuCode, String spec, String price, int stock) {}

    public record ProductDetail(ProductSummary product, List<SkuView> skus, List<String> images) {}

    public record LockedSku(long id, long productId, BigDecimal price, int stock, String productStatus, String skuStatus) {}
}
