package cn.edu.qhucraft.cart.persistence.row;

/**
 * cart_item 表行记录；购物车只保存用户、SKU 与数量，不占用库存。
 */
public record CartItemRow(Long id, Long userId, Long skuId, int quantity) {
}
