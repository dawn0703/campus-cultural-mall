package cn.edu.qhucraft.favorite;

import cn.edu.qhucraft.common.DomainException;
import cn.edu.qhucraft.common.PageResult;
import cn.edu.qhucraft.favorite.application.FavoriteDtos.FavoriteProductView;
import cn.edu.qhucraft.favorite.application.FavoriteService;
import cn.edu.qhucraft.testsupport.WrhMySqlTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.http.HttpStatus;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 收藏集成测试；在售、下架商品与收藏记录均为本类独立夹具。 */
@EnabledIfEnvironmentVariable(named = "RUN_MYSQL_TESTS", matches = "true")
class FavoriteServiceTest extends WrhMySqlTestSupport {

    @Autowired
    private FavoriteService favoriteService;

    private long member1;
    private long member2;
    private long onSaleProduct;
    private long offSaleProduct;

    @BeforeEach
    void seedFavorites() {
        member1 = createUser();
        member2 = createUser();
        onSaleProduct = createProduct("ON_SALE", 10, "ACTIVE").productId();
        offSaleProduct = createProduct("OFF_SALE", 10, "ACTIVE").productId();
        long member2Product = createProduct("ON_SALE", 10, "ACTIVE").productId();
        jdbc.update("INSERT INTO favorite (user_id, product_id) VALUES (?,?)", member1, onSaleProduct);
        jdbc.update("INSERT INTO favorite (user_id, product_id) VALUES (?,?)", member1, offSaleProduct);
        jdbc.update("INSERT INTO favorite (user_id, product_id) VALUES (?,?)", member2, member2Product);
    }

    @Test
    void repeatAddIsIdempotent() {
        favoriteService.add(member2, onSaleProduct);
        favoriteService.add(member2, onSaleProduct);
        PageResult<FavoriteProductView> page = favoriteService.list(member2, 1, 12);
        assertEquals(2, page.total());
    }

    @Test
    void offSaleProductCannotBeFavorited() {
        DomainException ex = assertThrows(DomainException.class,
                () -> favoriteService.add(member1, offSaleProduct));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
    }

    @Test
    void listKeepsOffSaleProductWithFlag() {
        PageResult<FavoriteProductView> page = favoriteService.list(member1, 1, 12);
        assertFalse(page.items().stream().filter(item -> item.id() == offSaleProduct).findFirst().orElseThrow().onSale());
        assertTrue(page.items().stream().filter(item -> item.id() == onSaleProduct).findFirst().orElseThrow().onSale());
    }
}
