package cn.edu.qhucraft.catalog.persistence.row;

import java.math.BigDecimal;

/**
 * 后台商品列表行记录；SKU 数量与最低价由子查询聚合，状态以数据库为准。
 */
public record AdminProductRow(
        Long id,
        String name,
        String status,
        String categoryName,
        String formName,
        Integer skuCount,
        BigDecimal minPrice) {
}
