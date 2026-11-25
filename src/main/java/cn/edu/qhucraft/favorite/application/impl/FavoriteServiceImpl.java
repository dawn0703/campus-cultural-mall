package cn.edu.qhucraft.favorite.application.impl;

import cn.edu.qhucraft.common.DomainException;
import cn.edu.qhucraft.common.PageResult;
import cn.edu.qhucraft.favorite.application.FavoriteDtos.FavoriteProductView;
import cn.edu.qhucraft.favorite.application.FavoriteService;
import cn.edu.qhucraft.favorite.persistence.FavoriteMapper;
import cn.edu.qhucraft.favorite.persistence.row.FavoriteProductRow;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 收藏实现。仅在 mysql profile 装配；scaffold 模式下不提供该 Bean。
 * 同一用户同一商品仅一条记录，重复收藏幂等；列表保留下架商品并标注状态。
 */
@Service
@Profile("mysql")
public class FavoriteServiceImpl implements FavoriteService {

    private static final int MAX_SIZE = 100;

    private final FavoriteMapper favoriteMapper;

    public FavoriteServiceImpl(FavoriteMapper favoriteMapper) {
        this.favoriteMapper = favoriteMapper;
    }

    @Override
    public PageResult<FavoriteProductView> list(long userId, int page, int size) {
        if (page < 1) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "INVALID_ARGUMENT", "page must be greater than or equal to 1");
        }
        if (size < 1 || size > MAX_SIZE) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "INVALID_ARGUMENT", "size must be between 1 and " + MAX_SIZE);
        }
        long total = favoriteMapper.countByUser(userId);
        List<FavoriteProductView> items;
        if (total == 0) {
            items = List.of();
        } else {
            int offset = (page - 1) * size;
            items = favoriteMapper.listByUser(userId, offset, size).stream()
                    .map(FavoriteServiceImpl::toView)
                    .collect(Collectors.toList());
        }
        return new PageResult<>(items, page, size, total);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void add(long userId, long productId) {
        String status = favoriteMapper.findProductStatus(productId);
        if (status == null || !"ON_SALE".equals(status)) {
            throw new DomainException(HttpStatus.NOT_FOUND, "NOT_FOUND", "商品不存在或已下架");
        }
        try {
            favoriteMapper.insertFavorite(userId, productId);
        } catch (DuplicateKeyException duplicate) {
            // 已收藏：唯一键兜底，幂等返回成功。
        }
    }

    @Override
    public void remove(long userId, long productId) {
        // 幂等取消：未收藏也返回成功。
        favoriteMapper.deleteFavorite(userId, productId);
    }

    private static FavoriteProductView toView(FavoriteProductRow row) {
        boolean onSale = "ON_SALE".equals(row.status());
        String minPrice = row.minPrice() == null ? null : money(row.minPrice());
        return new FavoriteProductView(row.id(), row.name(), minPrice, row.categoryId(),
                row.formId(), row.status(), onSale);
    }

    private static String money(BigDecimal price) {
        return price.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }
}
