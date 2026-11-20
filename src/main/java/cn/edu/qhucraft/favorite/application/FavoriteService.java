package cn.edu.qhucraft.favorite.application;

import cn.edu.qhucraft.catalog.application.CatalogDtos.ProductSummary;
import cn.edu.qhucraft.common.PageResult;

/**
 * Favorite contract. Implementation deferred (owner WRH).
 * Ownership must be enforced in the future service.
 */
public interface FavoriteService {

    PageResult<ProductSummary> list(long userId, int page, int size);

    void add(long userId, long productId);

    void remove(long userId, long productId);
}
