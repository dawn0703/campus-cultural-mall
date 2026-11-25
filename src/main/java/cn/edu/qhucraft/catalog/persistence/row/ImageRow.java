package cn.edu.qhucraft.catalog.persistence.row;

/**
 * product_image 表行记录；imageUrl 为站点相对 URL。
 */
public record ImageRow(
        Long id,
        String imageUrl,
        Integer sortOrder) {
}
