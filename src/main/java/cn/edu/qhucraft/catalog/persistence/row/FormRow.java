package cn.edu.qhucraft.catalog.persistence.row;

/**
 * product_form 表行记录（书签、徽章、帆布袋等商品形式字典）。
 */
public record FormRow(
        Long id,
        String code,
        String name,
        Integer sortOrder) {
}
