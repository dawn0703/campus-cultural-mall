package cn.edu.qhucraft.favorite;

import cn.edu.qhucraft.common.DomainException;
import cn.edu.qhucraft.common.PageResult;
import cn.edu.qhucraft.favorite.application.FavoriteService;
import cn.edu.qhucraft.favorite.application.FavoriteDtos.FavoriteProductView;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 收藏 Service 集成测试。仅在提供 DB_URL 的本地 mysql 环境启用；事务结束回滚，不污染种子数据。
 * 依赖 runtime/seed-wrh.sql：member1=1001（收藏 101 在售、105 下架），member2=1002（收藏 102）。
 */
@SpringBootTest(properties = "spring.profiles.active=mysql")
@Transactional
@EnabledIfEnvironmentVariable(named = "DB_URL", matches = ".+")
class FavoriteServiceIT {

    private static final long MEMBER1 = 1001L;
    private static final long MEMBER2 = 1002L;
    private static final Long PRODUCT_ON_SALE = 101L;
    private static final Long PRODUCT_OFF_SALE = 105L;

    @Autowired
    private FavoriteService favoriteService;

    @Test
    void repeatAddIsIdempotent() {
        favoriteService.add(MEMBER2, PRODUCT_ON_SALE);
        favoriteService.add(MEMBER2, PRODUCT_ON_SALE);
        PageResult<FavoriteProductView> page = favoriteService.list(MEMBER2, 1, 12);
        assertEquals(2, page.total());
    }

    @Test
    void offSaleProductCannotBeFavorited() {
        DomainException ex = assertThrows(DomainException.class,
                () -> favoriteService.add(MEMBER1, PRODUCT_OFF_SALE));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
    }

    @Test
    void listKeepsOffSaleProductWithFlag() {
        PageResult<FavoriteProductView> page = favoriteService.list(MEMBER1, 1, 12);
        FavoriteProductView offSale = page.items().stream()
                .filter(item -> PRODUCT_OFF_SALE.equals(item.id()))
                .findFirst().orElseThrow();
        FavoriteProductView onSale = page.items().stream()
                .filter(item -> PRODUCT_ON_SALE.equals(item.id()))
                .findFirst().orElseThrow();
        assertFalse(offSale.onSale());
        assertTrue(onSale.onSale());
    }
}
