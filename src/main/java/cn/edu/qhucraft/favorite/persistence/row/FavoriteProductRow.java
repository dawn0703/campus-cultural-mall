package cn.edu.qhucraft.favorite.persistence.row;

import java.math.BigDecimal;

/**
 * 收藏列表联表行记录；商品状态与在售 SKU 最低价均取自数据库。
 */
public record FavoriteProductRow(
        Long id,
        String name,
        BigDecimal minPrice,
        Long categoryId,
        Long formId,
        String status) {
}
