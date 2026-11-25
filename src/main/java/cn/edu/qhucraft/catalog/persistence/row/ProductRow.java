package cn.edu.qhucraft.catalog.persistence.row;

/**
 * product 表行记录（后台写侧）。售价与库存来自 SKU，商品表不保存价格。
 */
public record ProductRow(
        Long id,
        Long categoryId,
        Long formId,
        String name,
        String description,
        String status) {
}
