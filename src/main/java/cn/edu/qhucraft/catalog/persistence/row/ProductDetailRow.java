package cn.edu.qhucraft.catalog.persistence.row;

/**
 * 商品详情主行记录；分类与形式名称用于详情页展示。
 */
public record ProductDetailRow(
        Long id,
        Long categoryId,
        Long formId,
        String name,
        String description,
        String status,
        String categoryName,
        String formName,
        long favoriteCount) {
}
