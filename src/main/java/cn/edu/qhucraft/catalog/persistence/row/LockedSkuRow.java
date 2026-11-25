package cn.edu.qhucraft.catalog.persistence.row;

import java.math.BigDecimal;

/**
 * 库存锁定查询行记录；对应 InventoryPort 返回的 LockedSku 数据。
 */
public record LockedSkuRow(
        Long id,
        Long productId,
        BigDecimal price,
        Integer stock,
        String productStatus,
        String skuStatus) {
}
