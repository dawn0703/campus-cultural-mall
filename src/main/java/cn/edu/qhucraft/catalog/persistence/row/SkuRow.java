package cn.edu.qhucraft.catalog.persistence.row;

import java.math.BigDecimal;

/**
 * product_sku 表行记录；售价与库存均以数据库为准，不接受客户端传入。
 */
public record SkuRow(
        Long id,
        Long productId,
        String skuCode,
        String variantCode,
        String specLabel,
        String color,
        String sizeLabel,
        Integer capacityMl,
        BigDecimal price,
        Integer stock,
        String status) {
}
