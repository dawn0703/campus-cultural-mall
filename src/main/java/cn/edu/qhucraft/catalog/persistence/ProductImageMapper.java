package cn.edu.qhucraft.catalog.persistence;

import cn.edu.qhucraft.catalog.persistence.row.ImageRow;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 商品图片 Mapper。
 */
public interface ProductImageMapper {

    /**
     * 指定商品的图片，按排序号、id 升序，最小排序号为封面。
     */
    List<ImageRow> listByProduct(@Param("productId") long productId);

    /**
     * 新增图片记录。
     */
    void insertImage(@Param("productId") long productId,
                     @Param("imageUrl") String imageUrl,
                     @Param("altText") String altText,
                     @Param("sortOrder") int sortOrder);

    /**
     * 当前最大排序号；无图片返回 null。
     */
    Integer maxSortOrder(@Param("productId") long productId);

    int countByProduct(@Param("productId") long productId);

    ImageRow findByIdForProduct(@Param("productId") long productId, @Param("imageId") long imageId);

    int updateImageUrl(@Param("imageId") long imageId, @Param("imageUrl") String imageUrl);

    int deleteImage(@Param("productId") long productId, @Param("imageId") long imageId);

    int shiftSortOrders(@Param("productId") long productId, @Param("offset") int offset);

    int updateSortOrder(@Param("imageId") long imageId, @Param("sortOrder") int sortOrder);

    int countByImageUrl(@Param("imageUrl") String imageUrl);
}
