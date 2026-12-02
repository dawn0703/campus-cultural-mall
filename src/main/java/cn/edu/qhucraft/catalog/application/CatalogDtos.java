package cn.edu.qhucraft.catalog.application;

import java.math.BigDecimal;
import java.util.List;

public final class CatalogDtos {
    private CatalogDtos() {}

    public record CategoryView(Long id, Long parentId, String name, String code) {}

    public record ProductFormView(Long id, String name, String code) {}

    public record ProductSummary(Long id, String name, String minPrice, Long categoryId, Long formId, String coverUrl, long favoriteCount) {
        public ProductSummary(Long id, String name, String minPrice, Long categoryId, Long formId, String coverUrl) {
            this(id, name, minPrice, categoryId, formId, coverUrl, 0);
        }

        public ProductSummary(Long id, String name, String minPrice, Long categoryId, Long formId) {
            this(id, name, minPrice, categoryId, formId, null);
        }
    }

    public record SkuView(Long id, String skuCode, String spec, String price, int stock) {}

    public record ProductDetail(ProductSummary product, List<SkuView> skus, List<String> images, String description) {}

    public record LockedSku(long id, long productId, BigDecimal price, int stock, String productStatus, String skuStatus) {}
}
