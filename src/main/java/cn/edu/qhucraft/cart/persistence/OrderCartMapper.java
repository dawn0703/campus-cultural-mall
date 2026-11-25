package cn.edu.qhucraft.cart.persistence;

import cn.edu.qhucraft.cart.persistence.row.CartLineRow;
import cn.edu.qhucraft.cart.persistence.row.SkuSnapshotRow;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 订单结算所需的购物车/快照 Mapper。仅被 DatabaseOrderCartPort 使用，
 * 不依赖其他模块 Mapper。所有查询在调用方事务内执行。
 */
public interface OrderCartMapper {

    /**
     * 锁定单条属于 userId 的购物车行（SELECT ... FOR UPDATE，无 JOIN）。
     * 不存在或不属于该用户返回 null。
     */
    CartLineRow lockOwnedCartRow(@Param("userId") long userId, @Param("id") long id);

    /**
     * 读取 SKU 与商品快照（FOR SHARE），须在 InventoryPort.lockSkus 之后调用。
     */
    SkuSnapshotRow selectSkuSnapshotForShare(@Param("skuId") long skuId);

    /**
     * 读取商品首图（sort_order,id 升序第一条，FOR SHARE）；无图返回 null。
     */
    String selectFirstImageForShare(@Param("productId") long productId);

    /**
     * 删除属于 userId 的指定购物车行，返回影响行数。
     */
    int deleteOwnedByIds(@Param("userId") long userId, @Param("ids") List<Long> ids);
}
