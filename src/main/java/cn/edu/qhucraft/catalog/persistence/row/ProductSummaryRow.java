package cn.edu.qhucraft.catalog.persistence.row;

import java.math.BigDecimal;

/**
 * 商品列表行记录；minPrice 为该商品下启用 SKU 的最低售价，可能为空。
 */
public record ProductSummaryRow(
        Long id,
        String name,
        Long categoryId,
        Long formId,
        BigDecimal minPrice,
        String coverUrl,
        long favoriteCount) {
}
