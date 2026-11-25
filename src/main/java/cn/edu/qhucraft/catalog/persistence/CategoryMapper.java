package cn.edu.qhucraft.catalog.persistence;

import cn.edu.qhucraft.catalog.persistence.row.CategoryRow;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 分类 Mapper。公开查询仅返回启用分类；写侧供后台服务调用。
 */
public interface CategoryMapper {

    /**
     * 全部启用分类，按父分类、排序号、id 升序。
     */
    List<CategoryRow> listActiveCategories();

    /**
     * 存在在售（ON_SALE）商品的分类 id 集合，用于空分类过滤。
     */
    List<Long> listOnSaleCategoryIds();

    /**
     * 指定分类的直接子类 id 集合（两级结构）。
     */
    List<Long> listChildIds(@Param("parentId") Long parentId);

    /**
     * 按 id 查询分类（不限状态）；不存在返回 null。
     */
    CategoryRow findById(@Param("id") Long id);

    /**
     * 更新分类父级、名称与编码。
     *
     * @return 影响行数
     */
    int updateCategory(@Param("id") Long id,
                       @Param("parentId") Long parentId,
                       @Param("name") String name,
                       @Param("code") String code);

    /**
     * 编码是否已存在（排除指定分类时传 excludeId）。
     */
    boolean codeExists(@Param("code") String code, @Param("excludeId") Long excludeId);
}
