package cn.edu.qhucraft.catalog.persistence.row;

/**
 * category 表行记录。两级分类，父子关系由 parentId 表达。
 */
public record CategoryRow(
        Long id,
        Long parentId,
        String code,
        String name,
        Integer sortOrder,
        String status) {
}
