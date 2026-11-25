package cn.edu.qhucraft.cart.persistence.row;

/**
 * 加入购物车前的 SKU 校验行：仅回传 SKU 与所属商品状态，供 Service 判定是否可售。
 */
public record SkuCheckRow(
        Long skuId,
        String productStatus,
        String skuStatus) {
}
