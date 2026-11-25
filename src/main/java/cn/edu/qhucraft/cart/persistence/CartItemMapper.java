package cn.edu.qhucraft.cart.persistence;

import cn.edu.qhucraft.cart.persistence.row.CartItemRow;
import cn.edu.qhucraft.cart.persistence.row.CartItemViewRow;
import cn.edu.qhucraft.cart.persistence.row.SkuCheckRow;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 购物车 Mapper。所有权条件均带 user_id，跨用户操作由 Service 按影响行数判定 404。
 * 购物车不扣减库存，价格与库存只做读取展示。
 */
public interface CartItemMapper {

    /**
     * 本人全部购物车项，联表商品与 SKU，按购物车行 id 升序。
     */
    List<CartItemViewRow> listByUser(@Param("userId") long userId);

    /**
     * 按本人与购物车行 id 查询联表视图；不存在或不属于本人返回 null。
     */
    CartItemViewRow findViewById(@Param("userId") long userId, @Param("id") long id);

    /**
     * 按本人与 SKU 查询购物车行；不存在返回 null。
     */
    CartItemRow findByUserAndSku(@Param("userId") long userId, @Param("skuId") long skuId);

    /**
     * 按本人与 SKU 锁定购物车行（FOR UPDATE），用于同款合并并发控制；不存在返回 null。
     */
    CartItemRow lockByUserAndSku(@Param("userId") long userId, @Param("skuId") long skuId);

    /**
     * 加入前校验 SKU：联表商品取状态；不存在返回 null。
     */
    SkuCheckRow findSkuForAdd(@Param("skuId") long skuId);

    /**
     * 新增购物车行，主键回写 row.id。
     */
    void insertItem(CartItemRow row);

    /**
     * 同款合并累加：仅当属于本人且累加后数量不超过 99。
     *
     * @return 影响行数（0 表示不属于本人或超出数量上限）
     */
    int increaseQuantity(@Param("id") long id, @Param("userId") long userId, @Param("delta") int delta);

    /**
     * 按本人与购物车行 id 更新数量。
     *
     * @return 影响行数（0 表示不存在或不属于本人）
     */
    int updateQuantity(@Param("userId") long userId, @Param("id") long id, @Param("quantity") int quantity);

    /**
     * 按本人与购物车行 id 删除；幂等，影响行数不强制非 0。
     *
     * @return 影响行数
     */
    int remove(@Param("userId") long userId, @Param("id") long id);
}
