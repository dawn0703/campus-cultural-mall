package cn.edu.qhucraft.catalog.persistence;

import cn.edu.qhucraft.catalog.persistence.row.AdminProductRow;
import cn.edu.qhucraft.catalog.persistence.row.ProductDetailRow;
import cn.edu.qhucraft.catalog.persistence.row.ProductRow;
import cn.edu.qhucraft.catalog.persistence.row.ProductSummaryRow;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 商品查询 Mapper。公开列表与详情只返回 ON_SALE 商品；写侧方法供后台服务调用。
 */
public interface ProductMapper {

    /**
     * 统计符合筛选条件的在售商品数量。
     *
     * @param categoryIds 分类 id 集合（含展开后的子类），为空不过滤
     * @param formId      形式 id，为空不过滤
     * @param keyword     已转义的关键词，为空不过滤
     */
    long countOnSaleProducts(@Param("categoryIds") List<Long> categoryIds,
                             @Param("formId") Long formId,
                             @Param("keyword") String keyword);

    /**
     * 分页查询在售商品摘要，minPrice 取启用 SKU 最低售价。
     *
     * @param sort 排序白名单：LATEST / PRICE_ASC / PRICE_DESC
     */
    List<ProductSummaryRow> searchOnSaleProducts(@Param("categoryIds") List<Long> categoryIds,
                                                 @Param("formId") Long formId,
                                                 @Param("keyword") String keyword,
                                                 @Param("sort") String sort,
                                                 @Param("offset") int offset,
                                                 @Param("size") int size);

    /**
     * 按 id 查询在售商品详情；不存在或非 ON_SALE 返回 null。
     */
    ProductDetailRow findOnSaleById(@Param("id") long id);

    /**
     * 按 id 查询商品（不限状态）；不存在返回 null。供后台服务使用。
     */
    ProductDetailRow findById(@Param("id") long id);

    /**
     * 新增商品；record 不可变，主键通过 {@link #lastInsertId()} 在同一事务连接内取回。
     */
    void insertProduct(ProductRow row);

    /**
     * 当前连接最近一次插入的自增主键；须与 insert 在同一事务/连接内调用。
     */
    long lastInsertId();

    /**
     * 更新商品元数据（名称、分类、形式、描述），不触及库存与价格。
     *
     * @return 影响行数
     */
    int updateProductMetadata(@Param("id") long id,
                               @Param("name") String name,
                               @Param("categoryId") Long categoryId,
                               @Param("formId") Long formId,
                               @Param("description") String description);

    /**
     * 更新商品上下架状态。
     *
     * @return 影响行数
     */
    int updateProductStatus(@Param("id") long id, @Param("status") String status);

    /**
     * 分类是否存在且启用。
     */
    boolean categoryExists(@Param("id") Long id);

    /**
     * 商品形式是否存在。
     */
    boolean formExists(@Param("id") Long id);

    /**
     * 后台商品总数；keyword 为已转义关键词，status 为空不过滤。
     */
    long countAdminProducts(@Param("keyword") String keyword, @Param("status") String status);

    /**
     * 后台商品分页列表，含 SKU 数量与启用 SKU 最低价，按更新时间倒序。
     */
    List<AdminProductRow> searchAdminProducts(@Param("keyword") String keyword,
                                               @Param("status") String status,
                                               @Param("offset") int offset,
                                               @Param("size") int size);
}
