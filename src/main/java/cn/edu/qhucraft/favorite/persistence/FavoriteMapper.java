package cn.edu.qhucraft.favorite.persistence;

import cn.edu.qhucraft.favorite.persistence.row.FavoriteProductRow;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 收藏 Mapper。主键 (user_id,product_id) 保证同一用户同一商品仅一条记录。
 */
public interface FavoriteMapper {

    /**
     * 本人收藏总数。
     */
    long countByUser(@Param("userId") long userId);

    /**
     * 本人收藏分页列表，按收藏时间倒序、商品 id 倒序兜底。
     */
    List<FavoriteProductRow> listByUser(@Param("userId") long userId,
                                         @Param("offset") int offset,
                                         @Param("size") int size);

    /**
     * 按商品 id 查询状态；不存在返回 null。加入收藏前校验在售使用。
     */
    String findProductStatus(@Param("productId") long productId);

    /**
     * 新增收藏；重复主键由唯一索引兜底，Service 捕获重复键做幂等处理。
     */
    void insertFavorite(@Param("userId") long userId, @Param("productId") long productId);

    /**
     * 取消收藏；幂等，影响行数不强制非 0。
     */
    int deleteFavorite(@Param("userId") long userId, @Param("productId") long productId);
}
