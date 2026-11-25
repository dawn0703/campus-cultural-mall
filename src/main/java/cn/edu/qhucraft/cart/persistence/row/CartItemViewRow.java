package cn.edu.qhucraft.cart.persistence.row;

import java.math.BigDecimal;

/**
 * 购物车项联表视图行：商品名、SKU 规格、当前价格、库存与状态均取自数据库。
 * 价格、库存不信任客户端；available 由 Service 依据状态与库存计算。
 */
public record CartItemViewRow(
        Long id,
        Long skuId,
        String productName,
        String specLabel,
        String color,
        String sizeLabel,
        Integer capacityMl,
        BigDecimal price,
        Integer stock,
        String productStatus,
        String skuStatus,
        int quantity) {
}
