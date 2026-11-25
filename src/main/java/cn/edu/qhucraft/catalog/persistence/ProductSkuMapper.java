package cn.edu.qhucraft.catalog.persistence;

import cn.edu.qhucraft.catalog.persistence.row.LockedSkuRow;
import cn.edu.qhucraft.catalog.persistence.row.SkuRow;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 商品 SKU Mapper。公开详情仅返回启用（ACTIVE）款式；写侧与库存端口供后台/订单事务调用。
 */
public interface ProductSkuMapper {

    /**
     * 指定商品下的启用 SKU，按 id 升序。
     */
    List<SkuRow> listActiveByProduct(@Param("productId") long productId);

    /**
     * 指定商品下的全部 SKU（含禁用），按 id 升序。供后台管理使用。
     */
    List<SkuRow> listByProduct(@Param("productId") long productId);

    /**
     * 按 id 查询 SKU；不存在返回 null。
     */
    SkuRow findById(@Param("id") long id);

    /**
     * 新增 SKU；record 不可变，主键通过 {@link #lastInsertId()} 在同一事务连接内取回。初始库存由 Service 置 0。
     */
    void insertSku(SkuRow row);

    /**
     * 当前连接最近一次插入的自增主键；须与 insert 在同一事务/连接内调用。
     */
    long lastInsertId();

    /**
     * 更新 SKU 规格、价格与状态，不触及库存字段。
     *
     * @return 影响行数
     */
    int updateSkuMetadata(@Param("id") long id,
                          @Param("skuCode") String skuCode,
                          @Param("variantCode") String variantCode,
                          @Param("specLabel") String specLabel,
                          @Param("color") String color,
                          @Param("sizeLabel") String sizeLabel,
                          @Param("capacityMl") Integer capacityMl,
                          @Param("price") java.math.BigDecimal price,
                          @Param("status") String status);

    /**
     * 库存条件增减：stock + delta 不能为负。
     *
     * @return 影响行数（0 表示库存不足或 SKU 不存在）
     */
    int adjustStock(@Param("id") long id, @Param("delta") int delta);

    /**
     * 统计商品下启用 SKU 数量（上架校验用）。
     */
    int countActiveByProduct(@Param("productId") long productId);

    /**
     * skuCode 是否已存在（排除指定 SKU 时传 excludeId）。
     */
    boolean skuCodeExists(@Param("skuCode") String skuCode, @Param("excludeId") Long excludeId);

    /**
     * 同商品下 variantCode 是否已存在（排除指定 SKU 时传 excludeId）。
     */
    boolean variantExists(@Param("productId") long productId,
                          @Param("variantCode") String variantCode,
                          @Param("excludeId") Long excludeId);

    /**
     * 按 SKU id 解析去重升序商品 id（非锁定，product_id 不可变）。
     */

    /**
     * 按商品 id 升序逐行锁定商品（FOR UPDATE）。
     */
    List<Long> lockProductsBySkuIds(@Param("skuIds") List<Long> skuIds);

    List<Long> lockProductsByIds(@Param("productIds") List<Long> productIds);

    /**
     * 按 SKU id 升序逐行锁定 SKU（FOR UPDATE）并返回当前价格、库存与状态。
     */
    List<LockedSkuRow> lockBySkuIds(@Param("skuIds") List<Long> skuIds);

    /**
     * 扣减库存：仅当商品 ON_SALE、SKU ACTIVE 且库存充足时扣减。
     *
     * @return 影响行数（0 表示库存不足、禁用、下架或不存在）
     */
    int deductStock(@Param("id") long id, @Param("quantity") int quantity);

    /**
     * 归还库存。
     *
     * @return 影响行数（0 表示 SKU 不存在）
     */
    int restoreStock(@Param("id") long id, @Param("quantity") int quantity);
    List<Long> resolveProductIdsBySkuIds(@Param("skuIds") List<Long> skuIds);
    Long lockProductById(@Param("id") long id);
    SkuRow lockSkuById(@Param("id") long id);
    String currentProductStatus(@Param("id") long id);

}
